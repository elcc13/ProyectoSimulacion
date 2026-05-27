package proyectosimulacion.modelo;

/**
 * Entidad central del simulador hospitalario.
 *
 * Representa a un paciente desde su llegada al sistema hasta
 * su salida (alta, cita perdida o abandono). Contiene toda la
 * información clínica, administrativa y temporal necesaria para
 * modelar su recorrido por las áreas del hospital.
 *
 * El paciente es el objeto que viaja a través del simulador:
 *   - Llega como evento en la ColaPrioridad
 *   - Es procesado por MotorSimulacion en cada transición
 *   - Su estado es actualizado por CadenaMarkov
 *   - Sus timestamps son recolectados por RecolectorMetricas
 *
 * Historial de estados:
 *   Cada transición queda registrada en arreglos paralelos de
 *   estados y tiempos, permitiendo reconstruir el recorrido
 *   completo del paciente para análisis estadístico.
 *
 */
public class Paciente {

    // ── Niveles de prioridad clínica (triage) ─────────────────────────────────

    /**
     * Niveles de prioridad según el sistema de triage hospitalario.
     * Determinan el orden de atención en urgencias.
     */
    public enum Prioridad {
        CRITICO     ("Crítico",      1),
        URGENTE     ("Urgente",      2),
        MENOS_URGENTE("Menos urgente", 3),
        NO_URGENTE  ("No urgente",   4);

        private final String etiqueta;
        private final int nivel; // 1 = mayor prioridad

        Prioridad(String etiqueta, int nivel) {
            this.etiqueta = etiqueta;
            this.nivel    = nivel;
        }

        public String getEtiqueta() { return etiqueta; }
        public int getNivel()       { return nivel; }

        @Override
        public String toString() { return etiqueta; }
    }

    // ── Constantes ────────────────────────────────────────────────────────────

    /** Tamaño máximo del historial de estados por paciente */
    private static final int MAX_HISTORIAL = 20;

    // ── Identificación ────────────────────────────────────────────────────────

    /** Identificador único del paciente en la simulación */
    private final int id;

    /** Área donde el paciente inició su atención */
    private final TipoArea areaOrigen;

    /** Área donde se encuentra actualmente */
    private TipoArea areaActual;

    // ── Estado clínico ────────────────────────────────────────────────────────

    /** Estado actual del paciente en el sistema */
    private EstadoPaciente estadoActual;

    /** Prioridad clínica asignada en triage */
    private Prioridad prioridad;

    /** Indica si el paciente ya fue atendido en triage */
    private boolean triageRealizado;

    /** Indica si el paciente requiere hospitalización */
    private boolean requiereHospitalizacion;

    // ── Timestamps principales ────────────────────────────────────────────────

    /** Tiempo simulado de llegada al sistema */
    private double tiempoLlegada;

    /** Tiempo simulado de ingreso a hospitalización (si aplica) */
    private double tiempoIngresoHospitalizacion;

    /** Tiempo simulado en que inició la espera en cola */
    private double tiempoInicioEspera;

    /** Tiempo simulado en que inició su atención (fin de espera) */
    private double tiempoInicioAtencion;

    /** Tiempo simulado de salida del sistema */
    private double tiempoSalida;

    /** Hora programada de cita (solo Consulta Externa) */
    private double horaCitaProgramada;

    // ── Historial de transiciones ─────────────────────────────────────────────

    /** Secuencia de estados por los que ha pasado el paciente */
    private EstadoPaciente[] historialEstados;

    /** Tiempos correspondientes a cada transición del historial */
    private double[] historialTiempos;

    /** Número de transiciones registradas */
    private int contadorHistorial;

    // ── Recurso y cama asignados ──────────────────────────────────────────────

    /** Cama asignada al paciente (null si no está hospitalizado) */
    private Cama camaAsignada;

    /** ID del recurso (médico) asignado actualmente */
    private int idRecursoAsignado;

    // ── Constructor ───────────────────────────────────────────────────────────

    /**
     * Constructor principal.
     *
     * @param id           Identificador único del paciente
     * @param areaOrigen   Área donde llega inicialmente
     * @param tiempoLlegada Tiempo simulado de llegada
     */
    public Paciente(int id, TipoArea areaOrigen, double tiempoLlegada) {
        this.id             = id;
        this.areaOrigen     = areaOrigen;
        this.areaActual     = areaOrigen;
        this.tiempoLlegada  = tiempoLlegada;

        // Estado inicial según el área de origen
        this.estadoActual = areaOrigen == TipoArea.CONSULTA_EXTERNA
            ? EstadoPaciente.PROGRAMADO
            : EstadoPaciente.LLEGADA;

        this.prioridad               = Prioridad.NO_URGENTE;
        this.triageRealizado         = false;
        this.requiereHospitalizacion = false;
        this.tiempoInicioEspera           = -1.0;
        this.tiempoInicioAtencion         = -1.0;
        this.tiempoIngresoHospitalizacion = -1.0;
        this.tiempoSalida            = -1.0;
        this.horaCitaProgramada      = -1.0;
        this.camaAsignada            = null;
        this.idRecursoAsignado       = -1;

        // Inicializar historial
        this.historialEstados  = new EstadoPaciente[MAX_HISTORIAL];
        this.historialTiempos  = new double[MAX_HISTORIAL];
        this.contadorHistorial = 0;

        // Registrar estado inicial en historial
        registrarTransicion(this.estadoActual, tiempoLlegada);
    }

    /**
     * Constructor para paciente de Consulta Externa con cita programada.
     *
     * @param id                  Identificador único
     * @param tiempoLlegada       Tiempo real de llegada (con perturbación)
     * @param horaCitaProgramada  Hora original de la cita
     */
    public static Paciente conCitaProgramada(int id, double tiempoLlegada,
            double horaCitaProgramada) {
        Paciente p = new Paciente(id, TipoArea.CONSULTA_EXTERNA, tiempoLlegada);
        p.horaCitaProgramada = horaCitaProgramada;
        return p;
    }

    // ── Gestión de estados ────────────────────────────────────────────────────

    /**
     * Actualiza el estado actual del paciente y registra la transición
     * en el historial con su timestamp.
     *
     * Llamado por MotorSimulacion en cada evento del paciente.
     *
     * @param nuevoEstado  Estado al que transiciona
     * @param tiempoActual Tiempo simulado de la transición
     */
    public void transicionarA(EstadoPaciente nuevoEstado, double tiempoActual) {
        this.estadoActual = nuevoEstado;
        registrarTransicion(nuevoEstado, tiempoActual);

        // Actualizar timestamps específicos según el nuevo estado
        switch (nuevoEstado) {
            case EN_ESPERA:
                // Registrar solo la primera vez que entra a espera
                if (tiempoInicioEspera < 0) {
                    this.tiempoInicioEspera = tiempoActual;
                }
                break;
            case INGRESO:
                // Registrar momento de ingreso a hospitalización
                if (tiempoIngresoHospitalizacion < 0) {
                    this.tiempoIngresoHospitalizacion = tiempoActual;
                }
                break;
            case EN_TRIAGE:
                // Triage NO es espera — no afecta tiempoInicioAtencion
                break;
            case EN_CONSULTA:
            case EN_ATENCION:
                // Inicio real de atención médica
                if (tiempoInicioAtencion < 0) {
                    this.tiempoInicioAtencion = tiempoActual;
                    // Si nunca pasó por EN_ESPERA, registrar espera = 0
                    if (tiempoInicioEspera < 0) {
                        this.tiempoInicioEspera = tiempoActual;
                    }
                }
                break;
            case ALTA:
            case CITA_PERDIDA:
            case ABANDONO:
                this.tiempoSalida = tiempoActual;
                break;
            default:
                break;
        }
    }

    /**
     * Registra una entrada en el historial de transiciones.
     * Si el historial está lleno, la última entrada se sobreescribe.
     *
     * @param estado       Estado registrado
     * @param tiempoActual Tiempo de la transición
     */
    private void registrarTransicion(EstadoPaciente estado,
            double tiempoActual) {
        if (contadorHistorial < MAX_HISTORIAL) {
            historialEstados[contadorHistorial] = estado;
            historialTiempos[contadorHistorial] = tiempoActual;
            contadorHistorial++;
        } else {
            // Sobreescribir la última posición si se supera el límite
            historialEstados[MAX_HISTORIAL - 1] = estado;
            historialTiempos[MAX_HISTORIAL - 1] = tiempoActual;
        }
    }

    // ── Cálculo de métricas individuales ──────────────────────────────────────

    /**
     * Tiempo total de espera en cola del paciente.
     * Si nunca esperó en cola devuelve 0.
     *
     * @return Tiempo de espera en unidades de la simulación
     */
    public double getTiempoEspera() {
        if (tiempoInicioEspera < 0 || tiempoInicioAtencion < 0) return 0.0;
        return tiempoInicioAtencion - tiempoInicioEspera;
    }

    /**
     * Tiempo total de permanencia en el sistema.
     * Para hospitalizados: desde ingreso a hospitalización hasta alta.
     * Para los demás: desde llegada hasta salida.
     *
     * @return Tiempo en sistema, o -1 si el paciente aún no ha salido
     */
    public double getTiempoEnSistema() {
        if (tiempoSalida < 0) return -1.0;
        // Si fue hospitalizado, medir desde el ingreso a hospitalización
        if (tiempoIngresoHospitalizacion > 0) {
            return tiempoSalida - tiempoIngresoHospitalizacion;
        }
        return tiempoSalida - tiempoLlegada;
    }

    /**
     * Tiempo total desde llegada al sistema hasta la salida (siempre).
     *
     * @return Tiempo total incluyendo todo el recorrido
     */
    public double getTiempoTotalEnSistema() {
        if (tiempoSalida < 0) return -1.0;
        return tiempoSalida - tiempoLlegada;
    }

    /**
     * Tiempo de atención efectiva (sin contar espera).
     *
     * @return Tiempo de atención, o -1 si aún no ha salido
     */
    public double getTiempoAtencion() {
        if (tiempoSalida < 0 || tiempoInicioAtencion < 0) return -1.0;
        return tiempoSalida - tiempoInicioAtencion;
    }

    /**
     * Retraso respecto a la cita programada (solo Consulta Externa).
     * Positivo = llegó tarde, negativo = llegó antes.
     *
     * @return Minutos de desviación, o 0 si no aplica
     */
    public double getRetraso() {
        if (horaCitaProgramada < 0) return 0.0;
        return tiempoLlegada - horaCitaProgramada;
    }

    /**
     * Indica si la cita fue perdida por retraso excesivo.
     * Según el enunciado: perdida si retraso > 10 minutos.
     *
     * @param umbralMinutos Tolerancia máxima en minutos
     * @return true si el retraso supera el umbral
     */
    public boolean tieneCitaPerdida(double umbralMinutos) {
        return getRetraso() > umbralMinutos;
    }

    /**
     * Indica si el paciente ya salió del sistema.
     *
     * @return true si alcanzó un estado terminal
     */
    public boolean haSalido() {
        return estadoActual.esTerminal();
    }

    // ── Getters y Setters ─────────────────────────────────────────────────────

    public int getId()                      { return id; }
    public TipoArea getAreaOrigen()         { return areaOrigen; }
    public TipoArea getAreaActual()         { return areaActual; }
    public EstadoPaciente getEstadoActual() { return estadoActual; }
    public Prioridad getPrioridad()         { return prioridad; }
    public boolean isTriageRealizado()      { return triageRealizado; }
    public boolean isRequiereHospitalizacion() { return requiereHospitalizacion; }
    public double getTiempoLlegada()        { return tiempoLlegada; }
    public double getTiempoInicioEspera()          { return tiempoInicioEspera; }
    public double getTiempoIngresoHospitalizacion() { return tiempoIngresoHospitalizacion; }
    public double getTiempoInicioAtencion() { return tiempoInicioAtencion; }
    public double getTiempoSalida()         { return tiempoSalida; }
    public double getHoraCitaProgramada()   { return horaCitaProgramada; }
    public Cama getCamaAsignada()           { return camaAsignada; }
    public int getIdRecursoAsignado()       { return idRecursoAsignado; }
    public int getContadorHistorial()       { return contadorHistorial; }

    public void setAreaActual(TipoArea area)              { this.areaActual = area; }
    public void setPrioridad(Prioridad prioridad)         { this.prioridad = prioridad; }
    public void setTriageRealizado(boolean b)             { this.triageRealizado = b; }
    public void setRequiereHospitalizacion(boolean b)     { this.requiereHospitalizacion = b; }
    public void setCamaAsignada(Cama cama)                { this.camaAsignada = cama; }
    public void setIdRecursoAsignado(int id)              { this.idRecursoAsignado = id; }
    public void setHoraCitaProgramada(double hora)        { this.horaCitaProgramada = hora; }

    /**
     * Devuelve una copia del historial de estados registrados.
     *
     * @return Arreglo con los estados en orden cronológico
     */
    public EstadoPaciente[] getHistorialEstados() {
        EstadoPaciente[] copia = new EstadoPaciente[contadorHistorial];
        for (int i = 0; i < contadorHistorial; i++) {
            copia[i] = historialEstados[i];
        }
        return copia;
    }

    /**
     * Devuelve una copia del historial de tiempos registrados.
     *
     * @return Arreglo con los tiempos en orden cronológico
     */
    public double[] getHistorialTiempos() {
        double[] copia = new double[contadorHistorial];
        for (int i = 0; i < contadorHistorial; i++) {
            copia[i] = historialTiempos[i];
        }
        return copia;
    }

    // ── toString ──────────────────────────────────────────────────────────────

    @Override
    public String toString() {
        return String.format(
            "Paciente[id=%d, area=%s, estado=%s, prioridad=%s, " +
            "espera=%.2f, enSistema=%.2f]",
            id, areaActual, estadoActual, prioridad,
            getTiempoEspera(), getTiempoEnSistema()
        );
    }
}