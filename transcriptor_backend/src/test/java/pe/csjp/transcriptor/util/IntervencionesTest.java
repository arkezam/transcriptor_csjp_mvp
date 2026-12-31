package pe.csjp.transcriptor.util;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import pe.csjp.transcriptor.entity.Correccion;
import pe.csjp.transcriptor.entity.Intervencion;
import pe.csjp.transcriptor.entity.Palabra;
import pe.csjp.transcriptor.entity.enums.MotivoCorreccion;
import pe.csjp.transcriptor.entity.enums.OrigenTexto;
import pe.csjp.transcriptor.entity.enums.RolInterviniente;
import pe.csjp.transcriptor.entity.enums.SeccionActa;
import pe.csjp.transcriptor.entity.enums.TipoActo;

class IntervencionesTest {

    @Test
    void unirDeshaceUnaDivision() {
        Intervencion a = fila(TipoActo.ARGUMENTO, 10, "uno", "dos", "tres");
        List<Palabra> palabras = a.getPalabras();

        Intervenciones.unir(a, Intervenciones.dividir(a, 1));

        assertThat(a.getTextoLiteral()).isEqualTo("uno dos tres");
        assertThat(a.getPalabras()).isEqualTo(palabras);
        assertThat(a.getInicioSeg()).isEqualTo(10);
        assertThat(a.getFinSeg()).isEqualTo(13);
        assertThat(a.getActo()).isEqualTo(TipoActo.ARGUMENTO);
        assertThat(a.isClasificacionManual()).isTrue();
    }

    @Test
    void siSoloLaSegundaVaAlActaMandanSuActoYSuHablante() {
        Intervencion a = fila(TipoActo.OMITIR, 0, "bien");
        a.setRolCorregido(RolInterviniente.RELATOR);
        Intervencion b = fila(TipoActo.RESOLUCION, 1, "resuelve");
        b.setRolCorregido(RolInterviniente.JUEZ);
        b.setIndiceJuezCorregido(1);
        b.setSeccion(SeccionActa.INCIDENCIAS);
        texto(b, "RESOLUCIÓN N.° 15", OrigenTexto.MANUAL);

        Intervenciones.unir(a, b);

        assertThat(a.getActo()).isEqualTo(TipoActo.RESOLUCION);
        assertThat(a.getSeccion()).isEqualTo(SeccionActa.INCIDENCIAS);
        assertThat(a.getRolCorregido()).isEqualTo(RolInterviniente.JUEZ);
        assertThat(a.getIndiceJuezCorregido()).isEqualTo(1);
        assertThat(a.getTextoActa()).isEqualTo("RESOLUCIÓN N.° 15");
    }

    @Test
    void unaFilaOmitidaNoCambiaLaClasificacionDeLaAnterior() {
        Intervencion a = fila(TipoActo.RESOLUCION, 0, "resuelve");
        Intervenciones.unir(a, fila(TipoActo.SIN_CLASIFICAR, 1, "hágase", "saber"));
        assertThat(a.getActo()).isEqualTo(TipoActo.RESOLUCION);
    }

    @Test
    void dosSinClasificarSiguenDisponiblesParaLasReglasYLaIa() {
        Intervencion a = fila(TipoActo.SIN_CLASIFICAR, 0, "uno");
        Intervenciones.unir(a, fila(TipoActo.SIN_CLASIFICAR, 1, "dos"));
        assertThat(a.isClasificacionManual()).isFalse();
    }

    @Test
    void conservaLoEscritoAManoYDescartaLoDeLaIa() {
        Intervencion a = fila(TipoActo.ARGUMENTO, 0, "uno");
        texto(a, "Sostiene uno.", OrigenTexto.MANUAL);
        a.setConfirmada(true);
        Intervencion b = fila(TipoActo.ARGUMENTO, 1, "dos");
        texto(b, "Sostiene dos.", OrigenTexto.MANUAL);
        Intervenciones.unir(a, b);
        assertThat(a.getTextoActa()).isEqualTo("Sostiene uno.\nSostiene dos.");
        assertThat(a.isConfirmada()).isFalse();

        Intervencion c = fila(TipoActo.ARGUMENTO, 0, "uno");
        texto(c, "Resumen de la IA.", OrigenTexto.IA);
        c.setCitas(List.of("uno"));
        Intervenciones.unir(c, fila(TipoActo.ARGUMENTO, 1, "dos"));
        assertThat(c.getTextoActa()).isNull();
        assertThat(c.getOrigenTexto()).isNull();
        assertThat(c.getCitas()).isNull();
    }

    @Test
    void losGruposDeCorreccionNoSeRepiten() {
        Intervencion a = fila(TipoActo.ARGUMENTO, 0, "x");
        a.setPalabras(List.of(corregida("demandada", 0, 0)));
        Intervencion b = fila(TipoActo.ARGUMENTO, 1, "y");
        b.setPalabras(List.of(corregida("Puno", 1, 0), corregida("Coaquira", 2, 1)));

        Intervenciones.unir(a, b);

        assertThat(a.getPalabras()).extracting(p -> p.correccion().grupo()).containsExactly(0, 1, 2);
    }

    private static Palabra corregida(String texto, double t, int grupo) {
        return new Palabra(texto, t, t + 1, null, new Correccion(grupo, MotivoCorreccion.GLOSARIO, List.of()), null);
    }

    private static void texto(Intervencion i, String texto, OrigenTexto origen) {
        i.setTextoActa(texto);
        i.setOrigenTexto(origen);
    }

    private static Intervencion fila(TipoActo acto, double inicio, String... palabras) {
        List<Palabra> l = new java.util.ArrayList<>();
        for (String w : palabras) {
            l.add(new Palabra(w, inicio + l.size(), inicio + l.size() + 1, null));
        }
        Intervencion i = new Intervencion();
        i.setActo(acto);
        i.setInicioSeg(inicio);
        i.setFinSeg(inicio + l.size());
        i.setPalabras(l);
        i.setTextoLiteral(String.join(" ", palabras));
        return i;
    }
}
