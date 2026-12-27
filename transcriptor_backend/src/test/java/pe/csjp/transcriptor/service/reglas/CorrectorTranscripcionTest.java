package pe.csjp.transcriptor.service.reglas;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import pe.csjp.transcriptor.entity.Palabra;
import pe.csjp.transcriptor.entity.enums.MotivoCorreccion;
import pe.csjp.transcriptor.service.reglas.CorrectorTranscripcion.Vocabulario;

/** Nombres y expedientes inventados. */
class CorrectorTranscripcionTest {

    private static Vocabulario vocabulario() {
        return new Vocabulario()
                .persona("Néstor Huaraya Colquehuanca")
                .persona("Quispe Ccallo Rosmery")
                .persona("Gladys Zacarías Cutipa")
                .persona("Iván Condori Chata")
                .organizacion("Universidad Nacional Andina Tupac Catari")
                .reemplazo("de mandada", "demandada")
                .reemplazo("aposonamiento", "apersonamiento")
                .termino("colegiatura")
                .expediente("00415-2024-0-2101-JR-LA-01")
                .sede("Puno");
    }

    private static List<Palabra> palabras(String texto) {
        List<Palabra> out = new ArrayList<>();
        double t = 0;
        for (String w : texto.split(" ")) {
            out.add(new Palabra(w, t, t + 0.4, 0.9));
            t += 0.5;
        }
        return out;
    }

    private static String texto(List<Palabra> p) {
        return p.stream().map(Palabra::texto).collect(Collectors.joining(" "));
    }

    private static String corregido(String texto) {
        return texto(CorrectorTranscripcion.corregir(palabras(texto), vocabulario()).palabras());
    }

    @Test
    void glosario_une_palabras_y_conserva_los_tiempos_y_lo_que_se_oyo() {
        var r = CorrectorTranscripcion.corregir(palabras("la Universidad de Mandada presentó un escrito"), vocabulario());
        assertThat(texto(r.palabras())).isEqualTo("la Universidad demandada presentó un escrito");
        assertThat(r.correcciones()).isEqualTo(1);
        Palabra p = r.palabras().get(2);
        assertThat(p.inicio()).isEqualTo(1.0);
        assertThat(p.fin()).isEqualTo(1.9);
        assertThat(p.correccion().motivo()).isEqualTo(MotivoCorreccion.GLOSARIO);
        assertThat(p.correccion().antes()).extracting(Palabra::texto).containsExactly("de", "Mandada");
        assertThat(corregido("señalando el aposonamiento, de la parte")).isEqualTo("señalando el apersonamiento, de la parte");
    }

    @Test
    void puno_escrito_como_uno_en_fechas_y_en_el_distrito_judicial() {
        assertThat(corregido("Resolución número 14. 1.6 de mayo de 2026. Visto"))
                .isEqualTo("Resolución número 14. Puno, 6 de mayo de 2026. Visto");
        assertThat(corregido("Distrito Judicial de 1, se lleva adelante")).isEqualTo("Distrito Judicial de Puno, se lleva adelante");
        assertThat(corregido("tiene 1 minuto, el 1 de mayo y resolución número 1, 6 de mayo"))
                .isEqualTo("tiene 1 minuto, el 1 de mayo y resolución número 1, 6 de mayo");
        var otraSede = new Vocabulario().sede("Juliaca");
        assertThat(texto(CorrectorTranscripcion.corregir(palabras("Resolución 3. 1.6 de mayo"), otraSede).palabras()))
                .isEqualTo("Resolución 3. 1.6 de mayo");
    }

    @Test
    void numero_de_expediente_con_el_formato_oficial() {
        assertThat(corregido("del expediente número 00415-2024-0-2101-JR-LEAL-01. Demandante"))
                .isEqualTo("del expediente número 00415-2024-0-2101-JR-LA-01. Demandante");
        assertThat(corregido("los expedientes 415-2024 y 00784-2023-0-2101-JR-LA-01"))
                .isEqualTo("los expedientes 415-2024 y 00784-2023-0-2101-JR-LA-01");
    }

    @Test
    void nombres_que_se_parecen_al_oido() {
        assertThat(corregido("el abogado Néstor Guaraya Colquiguanca, con colegiatura"))
                .isEqualTo("el abogado Néstor Huaraya Colquehuanca, con colegiatura");
        assertThat(corregido("demandante doña Gladys Sacarías Kutipa contra"))
                .isEqualTo("demandante doña Gladys Zacarías Cutipa contra");
        assertThat(corregido("la Universidad. Danila Tupac Katari presentó"))
                .isEqualTo("la Universidad. Andina Tupac Catari presentó");
        assertThat(corregido("pedimos que acredite Quispe Callo")).isEqualTo("pedimos que acredite Quispe Ccallo");
    }

    @Test
    void no_toca_lo_que_ya_esta_bien_ni_las_palabras_comunes() {
        String bien = "Buenos días, señores magistrados. Bien, el abogado Néstor Huaraya Colquehuanca y la parte demandante.";
        assertThat(corregido(bien)).isEqualTo(bien);
        assertThat(corregido("Gracias doctor Condori, adelante")).isEqualTo("Gracias doctor Condori, adelante");
        assertThat(corregido("con las colegiaturas de ambos")).isEqualTo("con las colegiaturas de ambos");
        assertThat(corregido("con colegatura 4243")).isEqualTo("con colegiatura 4243");
        var v = new Vocabulario().termino("casilla electrónica").persona("DIEGO SALINAS MENDOZA");
        assertThat(texto(CorrectorTranscripcion.corregir(palabras("sus Casillas electrónicas y la Casilla Electrónica"), v).palabras()))
                .isEqualTo("sus Casillas electrónicas y la Casilla Electrónica");
        assertThat(texto(CorrectorTranscripcion.corregir(palabras("adelante, doctor Diego Salinas."), v).palabras()))
                .isEqualTo("adelante, doctor Diego Salinas.");
    }

    @Test
    void deshacer_devuelve_lo_que_se_oyo_y_no_se_vuelve_a_corregir() {
        Vocabulario v = vocabulario();
        var r = CorrectorTranscripcion.corregir(palabras("la Universidad de Mandada presentó"), v);
        int grupo = r.palabras().get(2).correccion().grupo();
        List<Palabra> deshecho = CorrectorTranscripcion.deshacer(r.palabras(), grupo);
        assertThat(texto(deshecho)).isEqualTo("la Universidad de Mandada presentó");
        assertThat(deshecho.get(2).sinCorregir()).isTrue();
        assertThat(deshecho.get(2).inicio()).isEqualTo(1.0);
        var otraVez = CorrectorTranscripcion.corregir(deshecho, v);
        assertThat(otraVez.correcciones()).isZero();
        assertThat(CorrectorTranscripcion.deshacer(r.palabras(), 99)).isNull();
    }

    @Test
    void volver_a_corregir_no_cambia_nada_y_numera_los_grupos_sin_repetir() {
        Vocabulario v = vocabulario();
        var r = CorrectorTranscripcion.corregir(palabras("la Universidad de Mandada y el aposonamiento"), v);
        assertThat(r.correcciones()).isEqualTo(2);
        assertThat(r.palabras().stream().filter(p -> p.correccion() != null).map(p -> p.correccion().grupo()).distinct())
                .hasSize(2);
        assertThat(CorrectorTranscripcion.corregir(r.palabras(), v).correcciones()).isZero();
    }

    @Test
    void texto_sin_tiempos_conserva_signos_y_saltos_de_linea() {
        assertThat(CorrectorTranscripcion.corregirTexto("Informa que la Universidad de Mandada presentó.\nOtro párrafo.",
                vocabulario())).isEqualTo("Informa que la Universidad demandada presentó.\nOtro párrafo.");
        assertThat(CorrectorTranscripcion.corregirTexto("Nada que cambiar.", vocabulario())).isEqualTo("Nada que cambiar.");
    }

    @Test
    void fonetica_del_castellano() {
        assertThat(CorrectorTranscripcion.fonetica("Velázquez")).isEqualTo(CorrectorTranscripcion.fonetica("Velásquez"));
        assertThat(CorrectorTranscripcion.fonetica("Huanca")).isEqualTo(CorrectorTranscripcion.fonetica("Guanca"));
        assertThat(CorrectorTranscripcion.fonetica("Ccallo")).isEqualTo(CorrectorTranscripcion.fonetica("Callo"));
    }
    @Test
    void frases_de_refuerzo_con_nombres_completos_sus_partes_sede_y_glosario() {
        List<String> f = new Vocabulario()
                .persona("HUARAYA COLQUEHUANCA NESTOR")
                .persona("Gladys Rubín de Celis")
                .organizacion("UNIVERSIDAD NACIONAL ANDINA TUPAC CATARI")
                .reemplazo("de mandada", "demandada")
                .termino("colegiatura")
                .sede("Puno")
                .persona(null)
                .frasesRefuerzo();
        // Persona: nombre en la forma del acta y en el orden en que se dice, tramos de dos palabras y sueltas
        assertThat(f).contains("Huaraya Colquehuanca Néstor", "Néstor Huaraya Colquehuanca", "Néstor Huaraya",
                "Huaraya Colquehuanca", "Néstor", "Huaraya", "Colquehuanca");
        // Un tramo no empieza ni termina en partícula; las partículas no van sueltas
        assertThat(f).contains("Gladys Rubín de Celis", "Rubín de Celis Gladys", "Gladys Rubín", "Rubín", "Celis")
                .doesNotContain("Rubín de", "de Celis", "de", "de Celis Gladys Rubín");
        // Organización: completa y tramos de hasta tres palabras, sin palabras sueltas
        assertThat(f).contains("Universidad Nacional Andina Tupac Catari", "Andina Tupac Catari", "Tupac Catari")
                .doesNotContain("Andina", "Universidad");
        // Los términos van también con mayúscula, para cuando empiezan una oración
        assertThat(f).contains("Puno", "colegiatura", "Colegiatura");
        // Las variantes del glosario son lo mal transcrito: nunca se refuerzan
        assertThat(f).doesNotContain("de mandada", "demandada");
        assertThat(f).doesNotHaveDuplicates();
    }

    @Test
    void sin_datos_no_hay_frases() {
        assertThat(new Vocabulario().frasesRefuerzo()).isEmpty();
    }
}
