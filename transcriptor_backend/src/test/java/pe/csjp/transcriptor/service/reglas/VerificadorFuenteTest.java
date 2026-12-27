package pe.csjp.transcriptor.service.reglas;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class VerificadorFuenteTest {

    private final VerificadorFuente verificador = new VerificadorFuente();

    @Test
    void leeNumerosEnCifrasYEnLetras() {
        assertThat(VerificadorFuente.numerosEn("el dos mil veinticinco")).contains("2025");
        assertThat(VerificadorFuente.numerosEn("ciento veinte soles")).contains("120");
        assertThat(VerificadorFuente.numerosEn("treinta y cinco días")).contains("35");
        assertThat(VerificadorFuente.numerosEn("tres mil quinientos")).contains("3500");
        assertThat(VerificadorFuente.numerosEn("S/ 1,500.00")).contains("1500");
        assertThat(VerificadorFuente.numerosEn("expediente 00123")).contains("123");
    }

    @Test
    void avisaCifrasYNombresQueNoEstanEnLaFuente() {
        assertThat(verificador.verificar("Sostiene que se le adeuda 3500 soles según el informe de Gutiérrez.",
                "se le debe tres mil quinientos soles", "")).containsExactly("Gutiérrez");
        assertThat(verificador.verificar("Solicita que se pague 4000 soles.", "pide tres mil soles", ""))
                .containsExactly("4000");
    }

    @Test
    void aceptaLoQueVieneDelExpediente() {
        assertThat(verificador.verificar("Señala que la empresa Andina no pagó la gratificación de 2024.",
                "la empresa no pagó la gratificación", "Empresa Andina SAC 2024")).isEmpty();
    }
}
