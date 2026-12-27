package pe.csjp.transcriptor.util;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;

class EnLetrasTest {

    @Test
    void fechas() {
        assertThat(EnLetras.fecha(LocalDate.of(2025, 12, 15))).isEqualTo("lunes quince de diciembre del año dos mil veinticinco");
        assertThat(EnLetras.fecha(LocalDate.of(2026, 3, 1))).isEqualTo("domingo primero de marzo del año dos mil veintiséis");
        assertThat(EnLetras.fecha(LocalDate.of(2000, 1, 1))).isEqualTo("sábado primero de enero del año dos mil");
        assertThat(EnLetras.fecha(LocalDate.of(2031, 7, 31))).isEqualTo("jueves treinta y uno de julio del año dos mil treinta y uno");
    }

    @Test
    void horas() {
        assertThat(EnLetras.hora(LocalTime.of(9, 30))).isEqualTo("nueve horas con treinta minutos de la mañana");
        assertThat(EnLetras.hora(LocalTime.of(13, 0))).isEqualTo("una hora de la tarde");
        assertThat(EnLetras.hora(LocalTime.of(12, 21))).isEqualTo("doce horas con veintiún minutos de la tarde");
        assertThat(EnLetras.hora(LocalTime.of(19, 31))).isEqualTo("siete horas con treinta y un minutos de la noche");
        assertThat(EnLetras.hora(LocalTime.of(0, 1))).isEqualTo("doce horas con un minuto de la mañana");
    }
}
