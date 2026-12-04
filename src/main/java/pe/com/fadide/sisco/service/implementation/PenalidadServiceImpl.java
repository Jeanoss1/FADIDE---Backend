package pe.com.fadide.sisco.service.implementation;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.temporal.ChronoUnit;
import java.util.List;

import lombok.RequiredArgsConstructor;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import pe.com.fadide.sisco.security.UsuarioActual;
import pe.com.fadide.sisco.dto.CalculoMoraDTO;
import pe.com.fadide.sisco.dto.FiltroBusqueda;
import pe.com.fadide.sisco.dto.PageResponse;
import pe.com.fadide.sisco.dto.PenalidadRequestDTO;
import pe.com.fadide.sisco.dto.PenalidadResponseDTO;
import pe.com.fadide.sisco.model.Contrato;
import pe.com.fadide.sisco.model.Penalidad;
import pe.com.fadide.sisco.repository.ContratoRepository;
import pe.com.fadide.sisco.repository.PenalidadRepository;
import pe.com.fadide.sisco.service.NotificacionService;
import pe.com.fadide.sisco.service.PenalidadService;
import pe.com.fadide.sisco.util.Especificaciones;

@Service
@RequiredArgsConstructor
public class PenalidadServiceImpl implements PenalidadService {

    private final PenalidadRepository penalidadRepository;
    private final ContratoRepository contratoRepository;
    private final NotificacionService notificacionService;
    private final UsuarioActual usuarioActual;

    private static final String TIPO_MORA = "MORA";
    private static final String TIPO_OTRA = "OTRA";
    private static final BigDecimal DIEZ_POR_CIENTO = new BigDecimal("0.10");

    // Valor de la UIT vigente (configurable con la variable de entorno SISCO_UIT)
    @Value("${sisco.uit:5500}")
    private BigDecimal uit;

    @Override
    @Transactional(readOnly = true)
    public List<PenalidadResponseDTO> findAll() {
        // El gestor solo ve las penalidades de los contratos de sus obras asignadas
        return penalidadRepository.findAll().stream()
                .filter(p -> usuarioActual.puedeVer(p.getContrato().getProyecto()))
                .map(this::toResponse)
                .toList();
    }

    @Override
    public PenalidadResponseDTO findById(Long id) {
        Penalidad penalidad = penalidadRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Penalidad no encontrada con ID: " + id));
        return toResponse(penalidad);
    }

    @Override
    @Transactional
    public PenalidadResponseDTO create(PenalidadRequestDTO dto) {
        Contrato contrato = buscarContrato(dto.getIdContrato());
        String tipo = dto.getTipo() == null ? TIPO_OTRA : dto.getTipo();

        BigDecimal montoUit;
        BigDecimal montoSoles;
        Integer dias = null;
        if (TIPO_MORA.equals(tipo)) {
            if (dto.getDiasAtraso() == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Los días de atraso son obligatorios para la penalidad por mora");
            }
            CalculoMoraDTO calculo = calcular(contrato, dto.getDiasAtraso());
            if (calculo.getPenalidadAplicable().signum() <= 0) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "La mora acumulada del contrato ya alcanzó el tope del 10 % del monto vigente");
            }
            dias = dto.getDiasAtraso();
            montoSoles = calculo.getPenalidadAplicable();
            montoUit = calculo.getEquivalenteUit();
        } else {
            if (dto.getMontoUit() == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El monto en UIT es obligatorio para otras penalidades");
            }
            montoUit = dto.getMontoUit();
            montoSoles = montoUit.multiply(uit).setScale(2, RoundingMode.HALF_UP);
        }

        Penalidad penalidad = Penalidad.builder()
                .tipo(tipo)
                .diasAtraso(dias)
                .montoUit(montoUit)
                .montoSoles(montoSoles)
                .fechaAplicacion(dto.getFechaAplicacion())
                .motivo(dto.getMotivo())
                .estado(dto.getEstado() != null ? dto.getEstado() : "APLICADA")
                .contrato(contrato)
                .build();

        Penalidad guardada = penalidadRepository.save(penalidad);
        String detalle = TIPO_MORA.equals(tipo)
                ? "Se registró una penalidad por mora de S/ " + montoSoles + " (" + dias + " días de atraso)"
                : "Se registró una penalidad de " + montoUit + " UIT";
        notificacionService.notificarObra(contrato.getProyecto().getIdProyecto(), "PENALIDAD_APLICADA",
                "Penalidad en " + contrato.getNumeroContrato(),
                detalle + " en el contrato " + contrato.getNumeroContrato() + ". Motivo: " + guardada.getMotivo(),
                "/pages/penalidad", null);
        return toResponse(guardada);
    }

    @Override
    @Transactional(readOnly = true)
    public CalculoMoraDTO calcularMora(Long idContrato, Integer diasAtraso) {
        if (diasAtraso == null || diasAtraso <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Los días de atraso deben ser mayores que cero");
        }
        return calcular(buscarContrato(idContrato), diasAtraso);
    }

    /*
     * Penalidad por mora (Reglamento de la Ley N.° 32069, art. 120):
     *   penalidad diaria = (0,10 x monto vigente) / (F x plazo vigente en días)
     *   F = 0,40 si el plazo es de hasta 60 días; F = 0,25 si es mayor de 60 días.
     * La mora acumulada del contrato no puede superar el 10 % del monto vigente.
     */
    private CalculoMoraDTO calcular(Contrato contrato, int dias) {
        BigDecimal monto = contrato.getMontoTotal();
        long plazo = ChronoUnit.DAYS.between(contrato.getFechaInicio(), contrato.getFechaFin());
        if (monto == null || monto.signum() <= 0 || plazo <= 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El contrato no tiene un monto o un plazo válido para calcular la mora");
        }
        BigDecimal f = plazo <= 60 ? new BigDecimal("0.40") : new BigDecimal("0.25");
        BigDecimal diaria = DIEZ_POR_CIENTO.multiply(monto)
                .divide(f.multiply(BigDecimal.valueOf(plazo)), 2, RoundingMode.HALF_UP);
        BigDecimal calculada = diaria.multiply(BigDecimal.valueOf(dias));
        BigDecimal tope = DIEZ_POR_CIENTO.multiply(monto).setScale(2, RoundingMode.HALF_UP);
        BigDecimal acumulada = penalidadRepository.sumarMoraDelContrato(contrato.getIdContrato());
        BigDecimal disponible = tope.subtract(acumulada).max(BigDecimal.ZERO);
        BigDecimal aplicable = calculada.min(disponible).setScale(2, RoundingMode.HALF_UP);
        return CalculoMoraDTO.builder()
                .montoVigente(monto)
                .plazoDias(plazo)
                .factorF(f)
                .penalidadDiaria(diaria)
                .diasAtraso(dias)
                .penalidadCalculada(calculada)
                .moraAcumulada(acumulada)
                .tope(tope)
                .penalidadAplicable(aplicable)
                .equivalenteUit(aplicable.divide(uit, 4, RoundingMode.HALF_UP))
                .topeAlcanzado(calculada.compareTo(disponible) > 0)
                .build();
    }

    // Además de buscarlo, verifica que el contrato sea de una obra asignada al gestor
    private Contrato buscarContrato(Long id) {
        Contrato contrato = contratoRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Contrato no encontrado con ID: " + id));
        usuarioActual.verificarObraAsignada(contrato.getProyecto());
        return contrato;
    }

    private PenalidadResponseDTO toResponse(Penalidad p) {
        return PenalidadResponseDTO.builder()
                .idPenalidad(p.getIdPenalidad())
                .tipo(p.getTipo() != null ? p.getTipo() : TIPO_OTRA)
                .diasAtraso(p.getDiasAtraso())
                .montoUit(p.getMontoUit())
                .montoSoles(p.getMontoSoles() != null ? p.getMontoSoles()
                        : p.getMontoUit().multiply(uit).setScale(2, RoundingMode.HALF_UP))
                .fechaAplicacion(p.getFechaAplicacion())
                .motivo(p.getMotivo())
                .estado(p.getEstado())
                .idContrato(p.getContrato().getIdContrato())
                .build();
    }

    // Listado paginado con búsqueda y filtros (GET /api/{recurso}/page)
    @Override
    @Transactional(readOnly = true)
    public PageResponse<PenalidadResponseDTO> buscar(FiltroBusqueda filtro, Pageable pageable) {
        return PageResponse.of(penalidadRepository.findAll(
                usuarioActual.filtrar(Especificaciones.penalidades(filtro), "contrato", "proyecto"), pageable), this::toResponse);
    }
}
