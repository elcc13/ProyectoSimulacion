package proyectosimulacion.dashboard;

import proyectosimulacion.metricas.ReporteSimulacion;
import proyectosimulacion.metricas.IntervaloConfianza;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;

/**
 * Genera y guarda reportes de simulación en archivos de texto plano.
 *
 * Usa los métodos de ReporteSimulacion para producir el contenido
 * y FileWriter estándar de Java para escribir los archivos.
 * No depende de Swing — puede usarse sin interfaz gráfica.
 *
 * Funcionalidades:
 *   - Exportar reporte individual de una corrida
 *   - Exportar comparación de múltiples escenarios
 *   - Exportar tabla de evolución temporal
 *   - Exportar intervalos de confianza
 */
public class ExportadorReportes {

    // ── Atributos ─────────────────────────────────────────────────────────────

    /** Directorio base donde se guardan los reportes */
    private String directorioSalida;

    /** Último archivo exportado */
    private String ultimoArchivoExportado;

    // ── Constructor ───────────────────────────────────────────────────────────

    /**
     * Constructor con directorio de salida.
     *
     * @param directorioSalida Ruta del directorio de salida
     */
    public ExportadorReportes(String directorioSalida) {
        this.directorioSalida       = directorioSalida;
        this.ultimoArchivoExportado = "";
    }

    /**
     * Constructor con directorio actual por defecto.
     */
    public ExportadorReportes() {
        this(".");
    }

    // ── Exportación de reportes ───────────────────────────────────────────────

    /**
     * Exporta el resumen ejecutivo de un reporte a un archivo de texto.
     *
     * @param reporte   Reporte a exportar
     * @param nombreArchivo Nombre del archivo (sin extensión)
     * @return true si la exportación fue exitosa
     */
    public boolean exportarReporte(ReporteSimulacion reporte,
            String nombreArchivo) {
        String ruta = directorioSalida + "/" + nombreArchivo + ".txt";
        try (PrintWriter writer = new PrintWriter(
                new FileWriter(ruta, false))) {

            writer.println(reporte.generarResumenEjecutivo());
            writer.println();
            writer.println("=== EVOLUCIÓN TEMPORAL ===");
            writer.println(reporte.generarTablaEvolucion(0));
            writer.println();
            writer.println(generarSeccionIntervalos(reporte));

            ultimoArchivoExportado = ruta;
            return true;

        } catch (IOException e) {
            System.err.println("Error exportando reporte: " + e.getMessage());
            return false;
        }
    }

    /**
     * Exporta la comparación entre dos escenarios.
     *
     * @param reporteA         Reporte del escenario A
     * @param reporteB         Reporte del escenario B
     * @param nombreEscenarioA Nombre del escenario A
     * @param nombreEscenarioB Nombre del escenario B
     * @param nombreArchivo    Nombre del archivo de salida
     * @return true si la exportación fue exitosa
     */
    public boolean exportarComparacion(ReporteSimulacion reporteA,
            ReporteSimulacion reporteB,
            String nombreEscenarioA, String nombreEscenarioB,
            String nombreArchivo) {

        String ruta = directorioSalida + "/" + nombreArchivo + ".txt";
        try (PrintWriter writer = new PrintWriter(
                new FileWriter(ruta, false))) {

            writer.println("╔══════════════════════════════════════╗");
            writer.println("║  ANÁLISIS COMPARATIVO DE ESCENARIOS  ║");
            writer.println("╚══════════════════════════════════════╝");
            writer.println();

            writer.println("── ESCENARIO A: " + nombreEscenarioA + " ──");
            writer.println(reporteA.generarResumenEjecutivo());
            writer.println();

            writer.println("── ESCENARIO B: " + nombreEscenarioB + " ──");
            writer.println(reporteB.generarResumenEjecutivo());
            writer.println();

            writer.println("── DIFERENCIAS ──");
            writer.println(reporteA.compararCon(reporteB,
                    nombreEscenarioA, nombreEscenarioB));

            ultimoArchivoExportado = ruta;
            return true;

        } catch (IOException e) {
            System.err.println("Error exportando comparación: "
                + e.getMessage());
            return false;
        }
    }

    /**
     * Exporta múltiples reportes de corridas independientes en un
     * solo archivo, útil para análisis de sensibilidad.
     *
     * @param reportes      Arreglo de reportes de cada corrida
     * @param nombreArchivo Nombre del archivo de salida
     * @return true si la exportación fue exitosa
     */
    public boolean exportarMultiplesCorridas(ReporteSimulacion[] reportes,
            String nombreArchivo) {

        if (reportes == null || reportes.length == 0) return false;

        String ruta = directorioSalida + "/" + nombreArchivo + ".txt";
        try (PrintWriter writer = new PrintWriter(
                new FileWriter(ruta, false))) {

            writer.println("╔══════════════════════════════════╗");
            writer.println("║  ANÁLISIS DE MÚLTIPLES CORRIDAS  ║");
            writer.println("╚══════════════════════════════════╝");
            writer.println(String.format("Total de corridas: %d\n",
                reportes.length));

            // Resumen de cada corrida
            for (int i = 0; i < reportes.length; i++) {
                writer.println(String.format(
                    "── CORRIDA %d ──", i + 1));
                writer.println(reportes[i].generarResumenEjecutivo());
                writer.println();
            }

            // Resumen estadístico agregado
            writer.println("── RESUMEN ESTADÍSTICO AGREGADO ──");
            writer.println(generarResumenAgregado(reportes));

            ultimoArchivoExportado = ruta;
            return true;

        } catch (IOException e) {
            System.err.println("Error exportando corridas: "
                + e.getMessage());
            return false;
        }
    }

    // ── Generación de secciones ───────────────────────────────────────────────

    /**
     * Genera la sección de intervalos de confianza del reporte.
     *
     * @param reporte Reporte con los intervalos calculados
     * @return String con la sección formateada
     */
    private String generarSeccionIntervalos(ReporteSimulacion reporte) {
        StringBuilder sb = new StringBuilder();
        sb.append("=== INTERVALOS DE CONFIANZA (95%) ===\n");

        IntervaloConfianza[] ics = {
            reporte.getIcEsperaUrgencias(),
            reporte.getIcEsperaConsulta(),
            reporte.getIcEstanciaHosp(),
            reporte.getIcTiempoEnSistema()
        };

        for (IntervaloConfianza ic : ics) {
            if (ic != null) {
                sb.append(String.format(
                    "  %-30s : [%8.3f, %8.3f]  (media=%.3f, n=%d)\n",
                    ic.getNombreMetrica(),
                    ic.getLimiteInferior(),
                    ic.getLimiteSuperior(),
                    ic.getMedia(),
                    ic.getN()
                ));
            }
        }
        return sb.toString();
    }

    /**
     * Genera un resumen estadístico agregado sobre múltiples corridas.
     * Calcula medias y desviaciones de las métricas principales.
     *
     * @param reportes Arreglo de reportes de corridas independientes
     * @return String con el resumen agregado
     */
    private String generarResumenAgregado(ReporteSimulacion[] reportes) {
        int n = reportes.length;

        // Extraer métricas de cada corrida
        double[] espeUrgencias  = new double[n];
        double[] espeConsulta   = new double[n];
        double[] estanciaHosp   = new double[n];
        double[] ocupCamas      = new double[n];
        double[] citasPerdidas  = new double[n];
        double[] abandono       = new double[n];

        for (int i = 0; i < n; i++) {
            espeUrgencias[i] = reportes[i].getEsperaPromedioUrgencias();
            espeConsulta[i]  = reportes[i].getEsperaPromedioConsulta();
            estanciaHosp[i]  = reportes[i].getEstanciaPromedioHospitalizacion();
            ocupCamas[i]     = reportes[i].getOcupacionHospitalaria() * 100;
            citasPerdidas[i] = reportes[i].getPorcentajeCitasPerdidas() * 100;
            abandono[i]      = reportes[i].getPorcentajeAbandono() * 100;
        }

        StringBuilder sb = new StringBuilder();
        sb.append(String.format("%-35s %-12s %-12s %-20s\n",
            "Métrica", "Media", "Desv.Std",
            "IC95%"));
        sb.append("-".repeat(80)).append("\n");

        sb.append(formatearFila("Espera prom. Urgencias (min)",
            espeUrgencias));
        sb.append(formatearFila("Espera prom. Consulta (min)",
            espeConsulta));
        sb.append(formatearFila("Estancia prom. Hosp (min)",
            estanciaHosp));
        sb.append(formatearFila("Ocupación camas (%)",
            ocupCamas));
        sb.append(formatearFila("Citas perdidas (%)",
            citasPerdidas));
        sb.append(formatearFila("Abandono global (%)",
            abandono));

        return sb.toString();
    }

    /**
     * Formatea una fila del resumen estadístico para una métrica.
     *
     * @param nombre Nombre de la métrica
     * @param datos  Arreglo de valores por corrida
     * @return Fila formateada con media, desviación e IC
     */
    private String formatearFila(String nombre, double[] datos) {
        double suma = 0.0;
        for (double v : datos) suma += v;
        double media = datos.length > 0 ? suma / datos.length : 0.0;

        double sumaVar = 0.0;
        for (double v : datos) sumaVar += (v - media) * (v - media);
        double desv = datos.length > 1
            ? Math.sqrt(sumaVar / (datos.length - 1)) : 0.0;

        double error  = datos.length > 0
            ? 1.96 * desv / Math.sqrt(datos.length) : 0.0;

        return String.format("%-35s %-12.3f %-12.3f [%.3f, %.3f]\n",
            nombre, media, desv,
            media - error, media + error
        );
    }

    // ── Getter / Setter ───────────────────────────────────────────────────────

    public String getDirectorioSalida()       { return directorioSalida; }
    public String getUltimoArchivoExportado() { return ultimoArchivoExportado; }

    public void setDirectorioSalida(String dir) {
        if (dir == null || dir.trim().isEmpty()) {
            throw new IllegalArgumentException(
                "El directorio no puede ser nulo o vacío."
            );
        }
        this.directorioSalida = dir;
    }

    @Override
    public String toString() {
        return String.format(
            "ExportadorReportes[directorio=%s, ultimo=%s]",
            directorioSalida, ultimoArchivoExportado
        );
    }
}