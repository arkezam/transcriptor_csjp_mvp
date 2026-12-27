package pe.csjp.transcriptor.util;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Nombres inventados. */
class NombresIntranetTest {

    @Test
    void ponePrimeroLosNombresDeLaPersona() {
        assertThat(NombresIntranet.persona("CASTILLO SOLORZANO RAUL ANIBAL", List.of())).isEqualTo("Raúl Aníbal Castillo Solórzano");
        assertThat(NombresIntranet.persona("CONDORI CHATA YESSICA", List.of())).isEqualTo("Yessica Condori Chata");
        assertThat(NombresIntranet.persona("RUBIN DE CELIS RIVAS GRACIANO", List.of())).isEqualTo("Graciano Rubín de Celis Rivas");
        assertThat(NombresIntranet.persona("QUISPE DE LA CRUZ JUAN", List.of())).isEqualTo("Juan Quispe de la Cruz");
        assertThat(NombresIntranet.persona("AGUILAR DE GONZALES GENOVEVA", List.of())).isEqualTo("Genoveva Aguilar de Gonzales");
        assertThat(NombresIntranet.persona("PAZ ANA", List.of())).isEqualTo("Ana Paz");
    }

    @Test
    void respetaElOrdenSiYaVieneNaturalOConMinusculas() {
        assertThat(NombresIntranet.persona("CATALINA ANGELA VASQUEZ HUAMANCIZA", List.of())).isEqualTo("Catalina Ángela Vásquez Huamanciza");
        assertThat(NombresIntranet.persona("Diego Abdel Najarro O’higgins", List.of())).isEqualTo("Diego Abdel Najarro O’Higgins");
        assertThat(NombresIntranet.persona("Carlo Eduardo CallanPerez", List.of())).isEqualTo("Carlo Eduardo Callan Pérez");
    }

    @Test
    void usaElOrdenDeOtraPlanillaAunqueElPdfHayaPegadoPalabras() {
        List<String> candidatos = List.of("Diego Salinas Mendoza", "ROGER DIAZ HAYTARA", "Guido Vivar Sedano");
        assertThat(NombresIntranet.persona("DIAZ HAYTARA ROGER", candidatos)).isEqualTo("Roger Díaz Haytara");
        assertThat(NombresIntranet.persona("SALINAS MENDOZA DIEGO", candidatos)).isEqualTo("Diego Salinas Mendoza");
        assertThat(NombresIntranet.persona("VIVARSEDANO GUIDO", candidatos)).isEqualTo("Guido Vivar Sedano");
    }

    @Test
    void lasPartesConservanApellidosPrimeroYLasEntidadesVanConMayusculaInicial() {
        assertThat(NombresIntranet.parte("CONDORI FLORES ALFREDO", "01234567")).isEqualTo("Condori Flores Alfredo");
        assertThat(NombresIntranet.parte("PROYECTO ESPECIAL BINACIONAL LAGO TITICACA", "20162117379"))
                .isEqualTo("Proyecto Especial Binacional Lago Titicaca");
        assertThat(NombresIntranet.parte("UNIVERSIDAD ANDINA NESTOR CACERES VELASQ UEZ", null))
                .isEqualTo("Universidad Andina Néstor Cáceres Velásquez");
        assertThat(NombresIntranet.parte("TIENDAS POR DEPARTAMENTO DEL SUR S.A.C.", null)).isEqualTo("Tiendas por Departamento del Sur S.A.C.");
        assertThat(NombresIntranet.parte("MUNICIP PROVINCIAL DE SAN ROMAN JULIACA", null)).isEqualTo("Municip Provincial de San Román Juliaca");
    }

    @Test
    void arreglaMateriaProcesoProcedenciaYResolucion() {
        assertThat(NombresIntranet.oracion("PAGO DE BENEFICIOS SOCIALES Y/O INDEMNIZACION U OTROS BENEFICIOS ECONOMICOS"))
                .isEqualTo("Pago de beneficios sociales y/o indemnización u otros beneficios económicos");
        assertThat(NombresIntranet.oracion("DESNATURALIZACIÓN DE CONTRATO")).isEqualTo("Desnaturalización de contrato");
        assertThat(NombresIntranet.proceso("ORDINARIO")).isEqualTo("Ordinario laboral (Nueva Ley Procesal del Trabajo)");
        assertThat(NombresIntranet.proceso("ABREVIADO")).isEqualTo("Abreviado laboral (Nueva Ley Procesal del Trabajo)");
        assertThat(NombresIntranet.procedencia("2° JUZGADO DE TRABAJO - ZONA NORTE - SEDE JULIACA"))
                .isEqualTo("Segundo Juzgado de Trabajo - Zona Norte - Sede Juliaca");
        assertThat(NombresIntranet.procedencia("JUZGADO DE TRABAJO TRANSITORIO -ZONA SUR- SEDE ANEXA PUNO"))
                .isEqualTo("Juzgado de Trabajo Transitorio - Zona Sur - Sede Anexa Puno");
        assertThat(NombresIntranet.resolucion("RESOLUCION 16: 23/01/2023")).isEqualTo("Resolución 16 del 23/01/2023");
    }

    @Test
    void reconoceElMismoNombreEnCualquierOrden() {
        assertThat(NombresIntranet.clave("Raúl Castillo")).isEqualTo(NombresIntranet.clave("CASTILLO RAUL"));
        assertThat(NombresIntranet.letras("VIVARSEDANO GUIDO")).isEqualTo(NombresIntranet.letras("Guido Vivar Sedano"));
    }
}
