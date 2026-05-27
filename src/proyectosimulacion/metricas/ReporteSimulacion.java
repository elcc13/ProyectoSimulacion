package proyectosimulacion.metricas;

/**
 * Consolida todos los resultados de una simulación en un objeto
 * estructurado y legible.
 *
 * Contiene:
 *   - Métricas por área (urgencias, consulta externa, hospitalización)
 *   - Intervalos de confianza sobre las métricas principales
 *   - Evolución temporal del sistema (snapshots)
 *   - Resumen ejecutivo para el dashboard
 *
 * Se construye al finalizar cada corrida mediante
 * RecolectorMetricas.construirReporte() y puede compararse
 * con otros reportes para análisis de sensibilidad.
 */
public class ReporteSimulacion {

    // ── Identificación ────────────────────────────────────────────────────────

    /** Número de corrida que generó este reporte */
    private final int numeroCorrida;

    /** Duración total de la simulación en minutos */
    private final double duracionSimulacion;

    /** Timestamp de creación del reporte */
    private final long timestampCreacion;

    // ── Métricas de Urgencias ─────────────────────────────────────────────────

    private final int    llegadasUrgencias;
    private final int    atendidosUrgencias;
    private final int    abandonosUrgencias;
    private final double esperaPromedioUrgencias;
    private final double tamanioPromedioColaUrgencias;
    private final double probSaturacionUrgencias;

    // ── Métricas de Consulta Externa ──────────────────────────────────────────

    private final int    llegadasConsulta;
    private final int    atendidosConsulta;
    private final int    citasPerdidas;
    private final double esperaPromedioConsulta;
    private final double tamanioPromedioColaConsulta;
    private final double porcentajeCitasPerdidas;

    // ── Métricas de Hospitalización ───────────────────────────────────────────

    private final int    llegadasHospitalizacion;
    private final int    altasHospitalizacion;
    private final double estanciaPromedioHospitalizacion;
    private final double ocupacionHospitalaria;

    // ── Métricas globales ─────────────────────────────────────────────────────

    private final int    totalPacientes;
    private final int    totalAltas;
    private final int    totalAbandonos;
    private final double porcentajeAbandono;

    // ── Intervalos de confianza ───────────────────────────────────────────────

    private IntervaloConfianza icEsperaUrgencias;
    private IntervaloConfianza icEsperaConsulta;
    private IntervaloConfianza icEstanciaHospitalizacion;
    private IntervaloConfianza icTiempoEnSistema;

    // ── Evolución temporal ────────────────────────────────────────────────────

    private final double[] snapTiempos;
    private final int[]    snapColaUrgencias;
    private final int[]    snapColaConsulta;
    private final int[]    snapColaHospitalizacion;
    private final double[] snapOcupacionCamas;
    private final int[]    snapPacientesEnSistema;
    private final int      numSnapshots;

    // ── Constructor ───────────────────────────────────────────────────────────

    /**
     * Constructor — se construye desde un RecolectorMetricas finalizado.
     *
     * @param recolector RecolectorMetricas con todos los datos acumulados
     */
    public ReporteSimulacion(RecolectorMetricas recolector) {
        this.numeroCorrida    = 0;
        this.duracionSimulacion = recolector.getTiempoSimulacion();
        this.timestampCreacion  = System.currentTimeMillis();

        // Urgencias
        this.llegadasUrgencias             = recolector.getLlegadasUrgencias();
        this.atendidosUrgencias            = recolector.getAtendidosUrgencias();
        this.abandonosUrgencias            = recolector.getAbandonosUrgencias();
        this.esperaPromedioUrgencias       = recolector.getEsperaPromedioUrgencias();
        this.tamanioPromedioColaUrgencias  = recolector.getTamanioPromedioColaUrgencias();
        this.probSaturacionUrgencias       = recolector.getProbSaturacionUrgencias();

        // Consulta Externa
        this.llegadasConsulta              = recolector.getLlegadasConsulta();
        this.atendidosConsulta             = recolector.getAtendidosConsulta();
        this.citasPerdidas                 = recolector.getCitasPerdidas();
        this.esperaPromedioConsulta        = recolector.getEsperaPromedioConsulta();
        this.tamanioPromedioColaConsulta   = recolector.getTamanioPromedioColaConsulta();
        this.porcentajeCitasPerdidas       = recolector.getPorcentajeCitasPerdidas();

        // Hospitalización
        this.llegadasHospitalizacion          = recolector.getLlegadasHospitalizacion();
        this.altasHospitalizacion             = recolector.getAltasHospitalizacion();
        this.estanciaPromedioHospitalizacion  = recolector.getEstanciaPromedioHospitalizacion();
        this.ocupacionHospitalaria            = recolector.getOcupacionHospitalaria();

        // Global
        this.totalPacientes    = recolector.getTotalPacientesCreados();
        this.totalAltas        = recolector.getTotalAltasGlobal();
        this.totalAbandonos    = recolector.getTotalAbandonosGlobal();
        this.porcentajeAbandono = recolector.getPorcentajeAbandono();

        // Intervalos de confianza desde datos individuales
        AnalizadorEstadistico analizador = recolector.getAnalizador();
        double[] tiemposEspera   = recolector.getTiemposEsperaObservados();
        double[] tiemposSistema  = recolector.getTiemposEnSistemaObservados();
        double[] tiemposEstancia = recolector.getTiemposEstanciaObservados();

        // IC espera urgencias — datos propios de urgencias
        this.icEsperaUrgencias = analizador.calcularIntervalo(
            "Espera Urgencias", filtrarPositivos(tiemposEspera));

        // IC espera consulta — datos propios de consulta externa
        double[] esperaConsulta = recolector.getTiemposEsperaConsultaObservados();
        this.icEsperaConsulta = analizador.calcularIntervalo(
            "Espera Consulta",
            esperaConsulta.length > 0 ? filtrarPositivos(esperaConsulta)
                                      : new double[]{0.0});

        // IC estancia hospitalización — datos propios
        this.icEstanciaHospitalizacion = analizador.calcularIntervalo(
            "Estancia Hospitalización",
            tiemposEstancia.length > 0 ? tiemposEstancia : new double[]{0.0});

        // IC tiempo en sistema global
        this.icTiempoEnSistema = analizador.calcularIntervalo(
            "Tiempo en Sistema",
            tiemposSistema.length > 0 ? tiemposSistema : new double[]{0.0});

        // Snapshots de evolución temporal
        this.numSnapshots            = recolector.getNumSnapshots();
        this.snapTiempos             = recolector.getSnapTiempos();
        this.snapColaUrgencias       = recolector.getSnapColaUrgencias();
        this.snapColaConsulta        = recolector.getSnapColaConsulta();
        this.snapColaHospitalizacion = recolector.getSnapColaHospitalizacion();
        this.snapOcupacionCamas      = recolector.getSnapOcupacionCamas();
        this.snapPacientesEnSistema  = recolector.getSnapPacientesEnSistema();
    }

    // ── Generación de texto ───────────────────────────────────────────────────

    /**
     * Genera el resumen ejecutivo del reporte.
     * Formato tabular legible para logs y consola.
     *
     * @return String con el resumen completo
     */
    public String generarResumenEjecutivo() {
        StringBuilder sb = new StringBuilder();
        String linea = "═".repeat(70) + "\n";

        sb.append(linea);
        sb.append(String.format(
            "  REPORTE DE SIMULACIÓN HOSPITALARIA   " +
            "Duración: %s\n",
            Reloj.formatearTiempo(duracionSimulacion)
        ));
        sb.append(linea);

        // ── Urgencias ─────────────────────────────────────────────────────────
        sb.append("\n▶ URGENCIAS\n");
        sb.append(String.format(
            "  Llegadas          : %d\n", llegadasUrgencias));
        sb.append(String.format(
            "  Atendidos         : %d\n", atendidosUrgencias));
        sb.append(String.format(
            "  Abandonos         : %d\n", abandonosUrgencias));
        sb.append(String.format(
            "  Espera promedio   : %.2f min\n", esperaPromedioUrgencias));
        sb.append(String.format(
            "  Cola promedio     : %.2f pac\n",
            tamanioPromedioColaUrgencias));
        sb.append(String.format(
            "  P(saturación)     : %.2f%%\n",
            probSaturacionUrgencias * 100));
        if (icEsperaUrgencias != null) {
            sb.append(String.format(
                "  IC95 espera       : [%.2f, %.2f] min\n",
                icEsperaUrgencias.getLimiteInferior(),
                icEsperaUrgencias.getLimiteSuperior()));
        }

        // ── Consulta Externa ──────────────────────────────────────────────────
        sb.append("\n▶ CONSULTA EXTERNA\n");
        sb.append(String.format(
            "  Llegadas          : %d\n", llegadasConsulta));
        sb.append(String.format(
            "  Atendidos         : %d\n", atendidosConsulta));
        sb.append(String.format(
            "  Citas perdidas    : %d (%.1f%%)\n",
            citasPerdidas, porcentajeCitasPerdidas * 100));
        sb.append(String.format(
            "  Espera promedio   : %.2f min\n", esperaPromedioConsulta));
        sb.append(String.format(
            "  Cola promedio     : %.2f pac\n",
            tamanioPromedioColaConsulta));

        // ── Hospitalización ───────────────────────────────────────────────────
        sb.append("\n▶ HOSPITALIZACIÓN\n");
        sb.append(String.format(
            "  Ingresos          : %d\n", llegadasHospitalizacion));
        sb.append(String.format(
            "  Altas             : %d\n", altasHospitalizacion));
        sb.append(String.format(
            "  Estancia promedio : %.2f min (%.1f días)\n",
            estanciaPromedioHospitalizacion,
            estanciaPromedioHospitalizacion / 1440.0));
        sb.append(String.format(
            "  Ocupación camas   : %.1f%%\n",
            ocupacionHospitalaria * 100));

        // ── Global ────────────────────────────────────────────────────────────
        sb.append("\n▶ GLOBAL\n");
        sb.append(String.format(
            "  Total pacientes   : %d\n", totalPacientes));
        sb.append(String.format(
            "  Total altas       : %d\n", totalAltas));
        sb.append(String.format(
            "  Total abandonos   : %d (%.1f%%)\n",
            totalAbandonos, porcentajeAbandono * 100));
        sb.append(String.format(
            "  Snapshots         : %d\n", numSnapshots));

        sb.append("\n").append(linea);
        return sb.toString();
    }

    /**
     * Genera un resumen de la evolución temporal del sistema.
     * Muestra los snapshots en formato tabular.
     *
     * @param maxFilas Máximo de filas a mostrar (0 = todas)
     * @return String con la tabla de evolución temporal
     */
    public String generarTablaEvolucion(int maxFilas) {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format(
            "%-12s %-10s %-10s %-10s %-12s %-10s\n",
            "Tiempo", "ColaUrg", "ColaCons", "ColaHosp",
            "OcupCamas%", "EnSistema"
        ));
        sb.append("-".repeat(68)).append("\n");

        int limite = maxFilas > 0
            ? Math.min(maxFilas, numSnapshots) : numSnapshots;

        for (int i = 0; i < limite; i++) {
            sb.append(String.format(
                "%-12s %-10d %-10d %-10d %-12.1f %-10d\n",
                Reloj.formatearTiempo(snapTiempos[i]),
                snapColaUrgencias[i],
                snapColaConsulta[i],
                snapColaHospitalizacion[i],
                snapOcupacionCamas[i] * 100,
                snapPacientesEnSistema[i]
            ));
        }
        return sb.toString();
    }

    /**
     * Compara este reporte con otro y genera un análisis de diferencias.
     *
     * @param otro          Reporte de comparación
     * @param nombreEscenarioA Nombre de este escenario
     * @param nombreEscenarioB Nombre del otro escenario
     * @return String con la comparación
     */
    public String compararCon(ReporteSimulacion otro,
            String nombreEscenarioA, String nombreEscenarioB) {
        StringBuilder sb = new StringBuilder();
        sb.append("=== COMPARACIÓN DE ESCENARIOS ===\n");
        sb.append(String.format("%-35s %-15s %-15s %-10s\n",
            "Métrica", nombreEscenarioA, nombreEscenarioB, "Diferencia"));
        sb.append("-".repeat(75)).append("\n");

        agregarFilaComparacion(sb, "Espera prom. Urgencias (min)",
            this.esperaPromedioUrgencias, otro.esperaPromedioUrgencias);
        agregarFilaComparacion(sb, "Espera prom. Consulta (min)",
            this.esperaPromedioConsulta, otro.esperaPromedioConsulta);
        agregarFilaComparacion(sb, "Estancia prom. Hosp (min)",
            this.estanciaPromedioHospitalizacion,
            otro.estanciaPromedioHospitalizacion);
        agregarFilaComparacion(sb, "Ocupación camas (%)",
            this.ocupacionHospitalaria * 100,
            otro.ocupacionHospitalaria * 100);
        agregarFilaComparacion(sb, "Citas perdidas (%)",
            this.porcentajeCitasPerdidas * 100,
            otro.porcentajeCitasPerdidas * 100);
        agregarFilaComparacion(sb, "Abandono global (%)",
            this.porcentajeAbandono * 100,
            otro.porcentajeAbandono * 100);

        return sb.toString();
    }

    private void agregarFilaComparacion(StringBuilder sb, String nombre,
            double valA, double valB) {
        double diff = valB - valA;
        String indicador = diff > 0 ? "↑" : diff < 0 ? "↓" : "=";
        sb.append(String.format("%-35s %-15.3f %-15.3f %s %.3f\n",
            nombre, valA, valB, indicador, Math.abs(diff)));
    }

    // ── Getters ───────────────────────────────────────────────────────────────

    public int    getNumeroCorrida()                    { return numeroCorrida; }
    public double getDuracionSimulacion()               { return duracionSimulacion; }
    public long   getTimestampCreacion()                { return timestampCreacion; }

    public int    getLlegadasUrgencias()                { return llegadasUrgencias; }
    public int    getAtendidosUrgencias()               { return atendidosUrgencias; }
    public int    getAbandonosUrgencias()               { return abandonosUrgencias; }
    public double getEsperaPromedioUrgencias()          { return esperaPromedioUrgencias; }
    public double getTamanioPromedioColaUrgencias()     { return tamanioPromedioColaUrgencias; }
    public double getProbSaturacionUrgencias()          { return probSaturacionUrgencias; }

    public int    getLlegadasConsulta()                 { return llegadasConsulta; }
    public int    getAtendidosConsulta()                { return atendidosConsulta; }
    public int    getCitasPerdidas()                    { return citasPerdidas; }
    public double getEsperaPromedioConsulta()           { return esperaPromedioConsulta; }
    public double getPorcentajeCitasPerdidas()          { return porcentajeCitasPerdidas; }

    public int    getLlegadasHospitalizacion()          { return llegadasHospitalizacion; }
    public int    getAltasHospitalizacion()             { return altasHospitalizacion; }
    public double getEstanciaPromedioHospitalizacion()  { return estanciaPromedioHospitalizacion; }
    public double getOcupacionHospitalaria()            { return ocupacionHospitalaria; }

    public int    getTotalPacientes()                   { return totalPacientes; }
    public int    getTotalAltas()                       { return totalAltas; }
    public int    getTotalAbandonos()                   { return totalAbandonos; }
    public double getPorcentajeAbandono()               { return porcentajeAbandono; }

    public IntervaloConfianza getIcEsperaUrgencias()    { return icEsperaUrgencias; }
    public IntervaloConfianza getIcEsperaConsulta()     { return icEsperaConsulta; }
    public IntervaloConfianza getIcEstanciaHosp()       { return icEstanciaHospitalizacion; }
    public IntervaloConfianza getIcTiempoEnSistema()    { return icTiempoEnSistema; }

    public int      getNumSnapshots()                   { return numSnapshots; }
    public double[] getSnapTiempos()                    { return snapTiempos; }
    public int[]    getSnapColaUrgencias()              { return snapColaUrgencias; }
    public int[]    getSnapColaConsulta()               { return snapColaConsulta; }
    public int[]    getSnapColaHospitalizacion()        { return snapColaHospitalizacion; }
    public double[] getSnapOcupacionCamas()             { return snapOcupacionCamas; }
    public int[]    getSnapPacientesEnSistema()         { return snapPacientesEnSistema; }

    // ── Helpers ──────────────────────────────────────────────────────────────

    /**
     * Filtra un arreglo devolviendo solo los valores > 0.
     * Evita que ceros (pacientes sin espera) distorsionen el IC.
     */
    private double[] filtrarPositivos(double[] datos) {
        if (datos == null || datos.length == 0) return new double[0];
        int count = 0;
        for (double v : datos) if (v > 0) count++;
        double[] resultado = new double[count];
        int idx = 0;
        for (double v : datos) if (v > 0) resultado[idx++] = v;
        return resultado;
    }

    // ── toString ──────────────────────────────────────────────────────────────

    @Override
    public String toString() {
        return String.format(
            "ReporteSimulacion[corrida=%d, pacientes=%d, " +
            "altas=%d, ocupacion=%.1f%%, duracion=%s]",
            numeroCorrida, totalPacientes, totalAltas,
            ocupacionHospitalaria * 100,
            Reloj.formatearTiempo(duracionSimulacion)
        );
    }
}

/**
 * Referencia local a Reloj para usar formatearTiempo sin importar
 * el paquete nucleo directamente desde el toString.
 * Nota: en el proyecto real el import de Reloj ya está disponible
 * a través de RecolectorMetricas.
 */
class Reloj {
    static String formatearTiempo(double minutos) {
        int dias  = (int) (minutos / 1440.0);
        int horas = (int) ((minutos % 1440.0) / 60.0);
        int mins  = (int) (minutos % 60.0);
        return String.format("%03dd %02d:%02d", dias, horas, mins);
    }
}