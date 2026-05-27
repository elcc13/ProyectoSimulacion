package proyectosimulacion.configuracion;

import proyectosimulacion.modelo.TipoArea;

/**
 * Agrupa los parámetros de configuración de una sola área hospitalaria.
 *
 * ConfiguracionSimulacion contiene tres instancias de esta clase,
 * una por área, organizando los parámetros de forma clara y evitando
 * tener decenas de atributos planos en un solo objeto.
 *
 * Cada instancia tiene su propio método de validación para verificar
 * que los parámetros del área son coherentes antes de iniciar
 * la simulación.
 */
public class ConfiguracionArea {

    // ── Identificación ────────────────────────────────────────────────────────

    /** Área hospitalaria que representa esta configuración */
    private final TipoArea tipoArea;

    // ── Parámetros de llegadas ────────────────────────────────────────────────

    /**
     * Tasa de llegadas lambda (pacientes/minuto).
     * Solo aplica a Urgencias (proceso de Poisson).
     * Para Consulta Externa se usa citasPorDia e intervaloCitas.
     */
    private double lambdaLlegadas;

    // ── Parámetros de tiempos de atención ─────────────────────────────────────

    /** Tiempo promedio de triage en minutos (solo Urgencias) */
    private double mediaTriage;

    /** Tiempo promedio de consulta médica en minutos */
    private double mediaConsulta;

    /** Tiempo promedio en observación en minutos */
    private double mediaObservacion;

    /** Tiempo promedio de atención en hospitalización en minutos */
    private double mediaAtencion;

    /** Tiempo promedio de estancia hospitalaria en minutos */
    private double mediaEstancia;

    /** Tiempo promedio de limpieza de cama en minutos */
    private double mediaLimpieza;

    // ── Parámetros de citas (Consulta Externa) ────────────────────────────────

    /** Desviación estándar de perturbación de llegada a citas en minutos */
    private double sigmaPerturbacionCitas;

    /** Umbral máximo de retraso aceptable en minutos */
    private double umbralRetrasoMinutos;

    /** Número de citas programadas por día */
    private int citasPorDia;

    /** Intervalo entre citas consecutivas en minutos */
    private double intervaloCitasMinutos;

    /** Hora de inicio de citas en minutos desde las 00:00 */
    private double horaInicioCitasMinutos;

    // ── Parámetros de recursos ────────────────────────────────────────────────

    /** Número de médicos disponibles en el área */
    private int numMedicos;

    /** Capacidad de atención simultánea por médico */
    private int capacidadPorMedico;

    /** Número total de camas (solo Hospitalización) */
    private int totalCamas;

    /** Capacidad máxima de la sala de espera */
    private int capacidadSalaEspera;

    // ── Constructor ───────────────────────────────────────────────────────────

    /**
     * Constructor con valores por defecto según el tipo de área.
     *
     * @param tipoArea Área hospitalaria a configurar
     */
    public ConfiguracionArea(TipoArea tipoArea) {
        this.tipoArea = tipoArea;
        establecerValoresPorDefecto();
    }

    // ── Valores por defecto ───────────────────────────────────────────────────

    /**
     * Establece valores por defecto razonables según el área.
     * Basados en parámetros típicos de hospitales medianos.
     */
    private void establecerValoresPorDefecto() {
        switch (tipoArea) {

            case URGENCIAS:
                // 4 pacientes/hora = 1 cada 15 min → lambda = 4/60
                this.lambdaLlegadas        = 4.0 / 60.0;
                this.mediaTriage           = 10.0;
                this.mediaConsulta         = 20.0;
                this.mediaObservacion      = 60.0;
                this.mediaAtencion         = 0.0;
                this.mediaEstancia         = 0.0;
                this.mediaLimpieza         = 0.0;
                this.sigmaPerturbacionCitas = 0.0;
                this.umbralRetrasoMinutos  = 0.0;
                this.citasPorDia           = 0;
                this.intervaloCitasMinutos = 0.0;
                this.horaInicioCitasMinutos = 0.0;
                this.numMedicos            = 3;
                this.capacidadPorMedico    = 1;
                this.totalCamas            = 0;
                this.capacidadSalaEspera   = 20;
                break;

            case CONSULTA_EXTERNA:
                this.lambdaLlegadas         = 0.0;
                this.mediaTriage            = 0.0;
                this.mediaConsulta          = 15.0;
                this.mediaObservacion       = 0.0;
                this.mediaAtencion          = 0.0;
                this.mediaEstancia          = 0.0;
                this.mediaLimpieza          = 0.0;
                // Según el enunciado: N(0, 10 minutos)
                this.sigmaPerturbacionCitas = 10.0;
                // Según el enunciado: perdida si retraso > 10 minutos
                this.umbralRetrasoMinutos   = 10.0;
                this.citasPorDia            = 20;
                this.intervaloCitasMinutos  = 30.0;
                // Citas desde las 8:00 AM = 480 minutos
                this.horaInicioCitasMinutos = 480.0;
                this.numMedicos             = 2;
                this.capacidadPorMedico     = 1;
                this.totalCamas             = 0;
                this.capacidadSalaEspera    = 15;
                break;

            case HOSPITALIZACION:
                this.lambdaLlegadas         = 0.0;
                this.mediaTriage            = 0.0;
                this.mediaConsulta          = 0.0;
                this.mediaObservacion       = 120.0;
                // Atención médica diaria: ~30 min
                this.mediaAtencion          = 30.0;
                // Estancia promedio: 3 días = 4320 minutos
                this.mediaEstancia          = 4320.0;
                // Limpieza de cama: ~15 minutos
                this.mediaLimpieza          = 15.0;
                this.sigmaPerturbacionCitas = 0.0;
                this.umbralRetrasoMinutos   = 0.0;
                this.citasPorDia            = 0;
                this.intervaloCitasMinutos  = 0.0;
                this.horaInicioCitasMinutos = 0.0;
                this.numMedicos             = 4;
                this.capacidadPorMedico     = 5;
                this.totalCamas             = 30;
                this.capacidadSalaEspera    = 10;
                break;
        }
    }

    // ── Validación ────────────────────────────────────────────────────────────

    /**
     * Valida que los parámetros del área sean coherentes.
     *
     * @return true si la configuración es válida
     * @throws IllegalStateException si hay parámetros inválidos
     */
    public boolean validar() {
        switch (tipoArea) {
            case URGENCIAS:
                if (lambdaLlegadas <= 0) throw new IllegalStateException(
                    "URGENCIAS: lambdaLlegadas debe ser > 0.");
                if (mediaTriage <= 0) throw new IllegalStateException(
                    "URGENCIAS: mediaTriage debe ser > 0.");
                if (mediaConsulta <= 0) throw new IllegalStateException(
                    "URGENCIAS: mediaConsulta debe ser > 0.");
                if (numMedicos <= 0) throw new IllegalStateException(
                    "URGENCIAS: numMedicos debe ser > 0.");
                break;

            case CONSULTA_EXTERNA:
                if (mediaConsulta <= 0) throw new IllegalStateException(
                    "CONSULTA_EXTERNA: mediaConsulta debe ser > 0.");
                if (sigmaPerturbacionCitas < 0) throw new IllegalStateException(
                    "CONSULTA_EXTERNA: sigmaPerturbacion debe ser >= 0.");
                if (umbralRetrasoMinutos <= 0) throw new IllegalStateException(
                    "CONSULTA_EXTERNA: umbralRetraso debe ser > 0.");
                if (citasPorDia <= 0) throw new IllegalStateException(
                    "CONSULTA_EXTERNA: citasPorDia debe ser > 0.");
                if (numMedicos <= 0) throw new IllegalStateException(
                    "CONSULTA_EXTERNA: numMedicos debe ser > 0.");
                break;

            case HOSPITALIZACION:
                if (mediaEstancia <= 0) throw new IllegalStateException(
                    "HOSPITALIZACION: mediaEstancia debe ser > 0.");
                if (mediaLimpieza <= 0) throw new IllegalStateException(
                    "HOSPITALIZACION: mediaLimpieza debe ser > 0.");
                if (totalCamas <= 0) throw new IllegalStateException(
                    "HOSPITALIZACION: totalCamas debe ser > 0.");
                if (numMedicos <= 0) throw new IllegalStateException(
                    "HOSPITALIZACION: numMedicos debe ser > 0.");
                break;
        }

        if (capacidadSalaEspera <= 0) throw new IllegalStateException(
            tipoArea + ": capacidadSalaEspera debe ser > 0.");

        return true;
    }

    // ── Getters ───────────────────────────────────────────────────────────────

    public TipoArea getTipoArea()              { return tipoArea; }
    public double getLambdaLlegadas()          { return lambdaLlegadas; }
    public double getMediaTriage()             { return mediaTriage; }
    public double getMediaConsulta()           { return mediaConsulta; }
    public double getMediaObservacion()        { return mediaObservacion; }
    public double getMediaAtencion()           { return mediaAtencion; }
    public double getMediaEstancia()           { return mediaEstancia; }
    public double getMediaLimpieza()           { return mediaLimpieza; }
    public double getSigmaPerturbacionCitas()  { return sigmaPerturbacionCitas; }
    public double getUmbralRetrasoMinutos()    { return umbralRetrasoMinutos; }
    public int    getCitasPorDia()             { return citasPorDia; }
    public double getIntervaloCitasMinutos()   { return intervaloCitasMinutos; }
    public double getHoraInicioCitasMinutos()  { return horaInicioCitasMinutos; }
    public int    getNumMedicos()              { return numMedicos; }
    public int    getCapacidadPorMedico()      { return capacidadPorMedico; }
    public int    getTotalCamas()              { return totalCamas; }
    public int    getCapacidadSalaEspera()     { return capacidadSalaEspera; }

    // ── Setters con validación ────────────────────────────────────────────────

    public void setLambdaLlegadas(double v) {
        if (v <= 0) throw new IllegalArgumentException(
            "lambdaLlegadas debe ser > 0.");
        this.lambdaLlegadas = v;
    }

    public void setMediaTriage(double v) {
        if (v <= 0) throw new IllegalArgumentException(
            "mediaTriage debe ser > 0.");
        this.mediaTriage = v;
    }

    public void setMediaConsulta(double v) {
        if (v <= 0) throw new IllegalArgumentException(
            "mediaConsulta debe ser > 0.");
        this.mediaConsulta = v;
    }

    public void setMediaObservacion(double v) {
        if (v <= 0) throw new IllegalArgumentException(
            "mediaObservacion debe ser > 0.");
        this.mediaObservacion = v;
    }

    public void setMediaAtencion(double v) {
        if (v <= 0) throw new IllegalArgumentException(
            "mediaAtencion debe ser > 0.");
        this.mediaAtencion = v;
    }

    public void setMediaEstancia(double v) {
        if (v <= 0) throw new IllegalArgumentException(
            "mediaEstancia debe ser > 0.");
        this.mediaEstancia = v;
    }

    public void setMediaLimpieza(double v) {
        if (v <= 0) throw new IllegalArgumentException(
            "mediaLimpieza debe ser > 0.");
        this.mediaLimpieza = v;
    }

    public void setSigmaPerturbacionCitas(double v) {
        if (v < 0) throw new IllegalArgumentException(
            "sigmaPerturbacion debe ser >= 0.");
        this.sigmaPerturbacionCitas = v;
    }

    public void setUmbralRetrasoMinutos(double v) {
        if (v <= 0) throw new IllegalArgumentException(
            "umbralRetraso debe ser > 0.");
        this.umbralRetrasoMinutos = v;
    }

    public void setCitasPorDia(int v) {
        if (v <= 0) throw new IllegalArgumentException(
            "citasPorDia debe ser > 0.");
        this.citasPorDia = v;
    }

    public void setIntervaloCitasMinutos(double v) {
        if (v <= 0) throw new IllegalArgumentException(
            "intervaloCitas debe ser > 0.");
        this.intervaloCitasMinutos = v;
    }

    public void setHoraInicioCitasMinutos(double v) {
        if (v < 0) throw new IllegalArgumentException(
            "horaInicio debe ser >= 0.");
        this.horaInicioCitasMinutos = v;
    }

    public void setNumMedicos(int v) {
        if (v <= 0) throw new IllegalArgumentException(
            "numMedicos debe ser > 0.");
        this.numMedicos = v;
    }

    public void setCapacidadPorMedico(int v) {
        if (v <= 0) throw new IllegalArgumentException(
            "capacidadPorMedico debe ser > 0.");
        this.capacidadPorMedico = v;
    }

    public void setTotalCamas(int v) {
        if (v <= 0) throw new IllegalArgumentException(
            "totalCamas debe ser > 0.");
        this.totalCamas = v;
    }

    public void setCapacidadSalaEspera(int v) {
        if (v <= 0) throw new IllegalArgumentException(
            "capacidadSalaEspera debe ser > 0.");
        this.capacidadSalaEspera = v;
    }

    // ── toString ──────────────────────────────────────────────────────────────

    @Override
    public String toString() {
        return String.format(
            "ConfiguracionArea[area=%s, medicos=%d, " +
            "capacidadEspera=%d, camas=%d]",
            tipoArea, numMedicos, capacidadSalaEspera, totalCamas
        );
    }
}
