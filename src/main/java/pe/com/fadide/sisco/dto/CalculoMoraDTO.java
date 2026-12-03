package pe.com.fadide.sisco.dto;

import lombok.*;

import java.math.BigDecimal;

// Resultado del cálculo de la penalidad por mora (Reglamento de la Ley N.° 32069, art. 120)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CalculoMoraDTO {
    private BigDecimal montoVigente;
    private Long plazoDias;
    private BigDecimal factorF;
    private BigDecimal penalidadDiaria;
    private Integer diasAtraso;
    private BigDecimal penalidadCalculada;
    private BigDecimal moraAcumulada;
    private BigDecimal tope;
    private BigDecimal penalidadAplicable;
    private BigDecimal equivalenteUit;
    private boolean topeAlcanzado;
}
