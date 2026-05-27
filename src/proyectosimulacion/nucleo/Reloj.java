package proyectosimulacion.nucleo;

/**
 * Mantiene y gestiona el tiempo simulado global del sistema DES.
 *
 * En un simulador de eventos discretos el tiempo no avanza de forma
 * continua sino que salta directamente de un evento al siguiente,
 * ignorando los intervalos sin actividad. Este es el principio
 * fundamental que hace eficiente a la simulación DES.
 *
 * El Reloj no mide tiempo real del computador — mide tiempo virtual
 * de la simulación en la unidad elegida (minutos recomendado).
 *
 * Unidad de tiempo recomendada: MINUTOS
 *   - 1 día    =  1,440 minutos
 *   - 1 semana = 10,080 minutos
 *   - 1 mes    = 43,200 minutos (30 días)
 *   - 1 año    = 525,600 minutos (365 días)
 *
 * Periodos de recolección de métricas:
 *   El Reloj conoce los intervalos de recolección configurados
 *   y determina cuándo programar el próximo evento
 *   RECOLECCION_METRICAS, permitiendo análisis semanal,
 *   mensual y anual como pide el enunciado.
 *
 */
public class Reloj {

    // ── Constantes de conversión de tiempo (en minutos) ───────────────────────

    public static final double MINUTOS_POR_HORA   = 60.0;
    public static final double MINUTOS_POR_DIA    = 1_440.0;
    public static final double MINUTOS_POR_SEMANA = 10_080.0;
    public static final double MINUTOS_POR_MES    = 43_200.0;
    public static final double MINUTOS_POR_ANIO   = 525_600.0;

    // ── Periodos de recolección predefinidos ──────────────────────────────────

    public static final double PERIODO_HORA    = MINUTOS_POR_HORA;
    public static final double PERIODO_DIA     = MINUTOS_POR_DIA;
    public static final double PERIODO_SEMANA  = MINUTOS_POR_SEMANA;
    public static final double PERIODO_MES     = MINUTOS_POR_MES;
    public static final double PERIODO_ANIO    = MINUTOS_POR_ANIO;

    // ── Estado del reloj ──────────────────────────────────────────────────────

    /** Tiempo actual de la simulación en minutos */
    private double tiempoActual;

    /** Tiempo en que inició la simulación (normalmente 0.0) */
    private final double tiempoInicio;

    /** Tiempo total configurado para la simulación */
    private final double tiempoFin;

    /** Indica si la simulación ha terminado */
    private boolean simulacionTerminada;

    // ── Control de periodos de recolección ────────────────────────────────────

    /** Intervalo de recolección de métricas configurado */
    private double periodoRecoleccion;

    /** Tiempo del próximo evento de recolección de métricas */
    private double proximaRecoleccion;

    // ── Estadísticas del reloj ────────────────────────────────────────────────

    /** Número total de eventos procesados */
    private long totalEventosProcesados;

    /** Número de avances de tiempo realizados */
    private long totalAvances;

    /** Mayor salto de tiempo registrado entre eventos consecutivos */
    private double mayorSaltoTiempo;

    /** Tiempo del último avance (para calcular delta) */
    private double tiempoUltimoAvance;

    // ── Constructor ───────────────────────────────────────────────────────────

    /**
     * Constructor principal.
     *
     * @param tiempoFin         Duración total de la simulación en minutos
     * @param periodoRecoleccion Intervalo de recolección de métricas en minutos
     */
    public Reloj(double tiempoFin, double periodoRecoleccion) {
        if (tiempoFin <= 0) {
            throw new IllegalArgumentException(
                "El tiempo de fin debe ser mayor que cero: " + tiempoFin
            );
        }
        if (periodoRecoleccion <= 0) {
            throw new IllegalArgumentException(
                "El periodo de recolección debe ser mayor que cero."
            );
        }

        this.tiempoActual         = 0.0;
        this.tiempoInicio         = 0.0;
        this.tiempoFin            = tiempoFin;
        this.simulacionTerminada  = false;
        this.periodoRecoleccion   = periodoRecoleccion;
        this.proximaRecoleccion   = periodoRecoleccion;

        this.totalEventosProcesados = 0;
        this.totalAvances           = 0;
        this.mayorSaltoTiempo       = 0.0;
        this.tiempoUltimoAvance     = 0.0;
    }

    /**
     * Constructor con periodo de recolección diario por defecto.
     *
     * @param tiempoFin Duración total en minutos
     */
    public Reloj(double tiempoFin) {
        this(tiempoFin, PERIODO_DIA);
    }

    // ── Métodos de fábrica para duraciones comunes ────────────────────────────

    /**
     * Crea un reloj configurado para simular N días.
     *
     * @param dias              Número de días a simular
     * @param periodoRecoleccion Intervalo de recolección en minutos
     * @return Reloj configurado
     */
    public static Reloj paraDias(int dias, double periodoRecoleccion) {
        return new Reloj(dias * MINUTOS_POR_DIA, periodoRecoleccion);
    }

    /**
     * Crea un reloj configurado para simular N semanas
     * con recolección semanal.
     *
     * @param semanas Número de semanas a simular
     * @return Reloj configurado
     */
    public static Reloj paraSemanas(int semanas) {
        return new Reloj(semanas * MINUTOS_POR_SEMANA, PERIODO_SEMANA);
    }

    /**
     * Crea un reloj configurado para simular N meses
     * con recolección mensual.
     *
     * @param meses Número de meses a simular
     * @return Reloj configurado
     */
    public static Reloj paraMeses(int meses) {
        return new Reloj(meses * MINUTOS_POR_MES, PERIODO_MES);
    }

    /**
     * Crea un reloj configurado para simular 1 año
     * con recolección mensual.
     *
     * @return Reloj configurado para simulación anual
     */
    public static Reloj paraAnio() {
        return new Reloj(MINUTOS_POR_ANIO, PERIODO_MES);
    }

    // ── Avance del tiempo ─────────────────────────────────────────────────────

    /**
     * Avanza el reloj al tiempo del siguiente evento.
     * Este es el mecanismo central del DES — el tiempo salta
     * directamente al instante del próximo suceso.
     *
     * @param nuevoTiempo Tiempo del siguiente evento a procesar
     */
    public void avanzarA(double nuevoTiempo) {
        if (nuevoTiempo < tiempoActual) {
            throw new IllegalArgumentException(
                String.format(
                    "El tiempo no puede retroceder. Actual: %.4f, Nuevo: %.4f",
                    tiempoActual, nuevoTiempo)
            );
        }

        double salto = nuevoTiempo - tiempoActual;
        if (salto > mayorSaltoTiempo) {
            mayorSaltoTiempo = salto;
        }

        tiempoUltimoAvance = tiempoActual;
        tiempoActual       = nuevoTiempo;
        totalAvances++;

        // Verificar si la simulación llegó a su fin
        if (tiempoActual >= tiempoFin) {
            simulacionTerminada = true;
        }
    }

    /**
     * Registra que un evento fue procesado en el tiempo actual.
     * Incrementa el contador de eventos procesados.
     */
    public void registrarEventoProcesado() {
        totalEventosProcesados++;
    }

    // ── Control de recolección de métricas ────────────────────────────────────

    /**
     * Verifica si es momento de recolectar métricas.
     * Retorna true si el tiempo actual alcanzó o superó
     * el tiempo de la próxima recolección programada.
     *
     * @return true si se deben recolectar métricas ahora
     */
    public boolean esHoraDeRecolectar() {
        return tiempoActual >= proximaRecoleccion
            && proximaRecoleccion <= tiempoFin;
    }

    /**
     * Avanza el marcador de próxima recolección al siguiente periodo.
     * Llamar después de cada recolección de métricas.
     */
    public void registrarRecoleccion() {
        proximaRecoleccion += periodoRecoleccion;
    }

    /**
     * Calcula el tiempo restante hasta la próxima recolección.
     *
     * @return Minutos hasta la próxima recolección
     */
    public double getTiempoHastaProximaRecoleccion() {
        return Math.max(0.0, proximaRecoleccion - tiempoActual);
    }

    // ── Consultas de estado ───────────────────────────────────────────────────

    /**
     * @return true si la simulación ha alcanzado su tiempo de fin
     */
    public boolean isSimulacionTerminada() {
        return simulacionTerminada;
    }

    /**
     * @return true si el tiempo dado está dentro del rango de simulación
     */
    public boolean esTiempoValido(double tiempo) {
        return tiempo >= tiempoInicio && tiempo <= tiempoFin;
    }

    /**
     * Tiempo transcurrido desde el inicio de la simulación.
     *
     * @return Minutos transcurridos
     */
    public double getTiempoTranscurrido() {
        return tiempoActual - tiempoInicio;
    }

    /**
     * Tiempo restante hasta el fin de la simulación.
     *
     * @return Minutos restantes
     */
    public double getTiempoRestante() {
        return Math.max(0.0, tiempoFin - tiempoActual);
    }

    /**
     * Porcentaje de avance de la simulación en [0.0, 1.0].
     *
     * @return Fracción completada de la simulación
     */
    public double getPorcentajeAvance() {
        return Math.min(1.0, tiempoActual / tiempoFin);
    }

    /**
     * Delta de tiempo del último avance realizado.
     *
     * @return Salto de tiempo del último avance
     */
    public double getDeltaUltimoAvance() {
        return tiempoActual - tiempoUltimoAvance;
    }

    // ── Conversiones de tiempo ────────────────────────────────────────────────

    /**
     * Convierte el tiempo actual a horas.
     *
     * @return Tiempo actual en horas
     */
    public double getTiempoEnHoras() {
        return tiempoActual / MINUTOS_POR_HORA;
    }

    /**
     * Convierte el tiempo actual a días.
     *
     * @return Tiempo actual en días
     */
    public double getTiempoEnDias() {
        return tiempoActual / MINUTOS_POR_DIA;
    }

    /**
     * Convierte el tiempo actual a semanas.
     *
     * @return Tiempo actual en semanas
     */
    public double getTiempoEnSemanas() {
        return tiempoActual / MINUTOS_POR_SEMANA;
    }

    /**
     * Convierte minutos a una cadena legible hh:mm:ss.
     *
     * @param minutos Tiempo en minutos a convertir
     * @return String con formato "DDd HH:MM"
     */
    public static String formatearTiempo(double minutos) {
        int dias    = (int) (minutos / MINUTOS_POR_DIA);
        int horas   = (int) ((minutos % MINUTOS_POR_DIA) / MINUTOS_POR_HORA);
        int mins    = (int) (minutos % MINUTOS_POR_HORA);
        return String.format("%03dd %02d:%02d", dias, horas, mins);
    }

    /**
     * Reinicia el reloj para una nueva corrida de simulación.
     * Mantiene la configuración (tiempoFin, periodo) pero
     * resetea el tiempo actual y las estadísticas.
     */
    public void reiniciar() {
        this.tiempoActual           = 0.0;
        this.simulacionTerminada    = false;
        this.proximaRecoleccion     = periodoRecoleccion;
        this.totalEventosProcesados = 0;
        this.totalAvances           = 0;
        this.mayorSaltoTiempo       = 0.0;
        this.tiempoUltimoAvance     = 0.0;
    }

    // ── Getters ───────────────────────────────────────────────────────────────

    public double getTiempoActual()           { return tiempoActual; }
    public double getTiempoInicio()           { return tiempoInicio; }
    public double getTiempoFin()              { return tiempoFin; }
    public double getPeriodoRecoleccion()     { return periodoRecoleccion; }
    public double getProximaRecoleccion()     { return proximaRecoleccion; }
    public long getTotalEventosProcesados()   { return totalEventosProcesados; }
    public long getTotalAvances()             { return totalAvances; }
    public double getMayorSaltoTiempo()       { return mayorSaltoTiempo; }

    public void setPeriodoRecoleccion(double periodo) {
        if (periodo <= 0) {
            throw new IllegalArgumentException(
                "El periodo debe ser mayor que cero."
            );
        }
        this.periodoRecoleccion = periodo;
    }

    // ── toString ──────────────────────────────────────────────────────────────

    @Override
    public String toString() {
        return String.format(
            "Reloj[tiempo=%s (%.2f min), avance=%.1f%%, " +
            "eventos=%d, proximaRecoleccion=%s]",
            formatearTiempo(tiempoActual),
            tiempoActual,
            getPorcentajeAvance() * 100,
            totalEventosProcesados,
            formatearTiempo(proximaRecoleccion)
        );
    }
}