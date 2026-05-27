package proyectosimulacion.modelo;

/**
 * Representa un área de atención del hospital dentro del simulador.
 *
 * Contiene los recursos, camas (si aplica), cola de pacientes en espera
 * y métricas locales de cada área. Es el contenedor principal que agrupa
 * todo lo necesario para simular una sección del hospital.
 *
 * Las tres áreas del sistema son instancias configuradas de esta clase:
 *   - Urgencias:        con triage, proceso Poisson, sin camas propias
 *   - Consulta Externa: con citas programadas, sin triage, sin camas
 *   - Hospitalización:  con camas, sin triage, admisión condicional
 *
 * Relación con el sistema:
 *   - MotorSimulacion consulta disponibilidad antes de asignar pacientes
 *   - GestorColas opera sobre la cola interna de cada área
 *   - RecolectorMetricas lee las métricas locales periódicamente
 *   - ConfiguracionArea (paquete configuracion) inicializa esta clase
 *
 */
public class AreaAtencion {

    // ── Constantes ────────────────────────────────────────────────────────────

    /** Tamaño máximo de la cola de espera del área */
    private static final int MAX_COLA = 200;

    /** Tamaño máximo del arreglo de recursos del área */
    private static final int MAX_RECURSOS = 50;

    /** Tamaño máximo del arreglo de camas del área */
    private static final int MAX_CAMAS = 200;

    // ── Identificación ────────────────────────────────────────────────────────

    /** Tipo de área hospitalaria */
    private final TipoArea tipo;

    /** Nombre descriptivo del área */
    private final String nombre;

    // ── Recursos del área ─────────────────────────────────────────────────────

    /** Médicos y consultorios del área */
    private Recurso[] recursos;
    private int contadorRecursos;

    /** Camas del área (solo Hospitalización) */
    private Cama[] camas;
    private int contadorCamas;

    // ── Cola de espera ────────────────────────────────────────────────────────

    /**
     * Cola de pacientes esperando ser atendidos.
     * Implementada como arreglo circular para eficiencia.
     */
    private Paciente[] colaEspera;
    private int cabezaCola;
    private int colaCola;
    private int tamanioCola;

    /** Capacidad máxima de la sala de espera */
    private final int capacidadSalaEspera;

    // ── Estado del área ───────────────────────────────────────────────────────

    /** Indica si el área está activa en la simulación */
    private boolean activa;

    /** Indica si el área está saturada (cola llena) */
    private boolean saturada;

    // ── Métricas locales acumuladas ───────────────────────────────────────────

    /** Total de pacientes que ingresaron al área */
    private int totalPacientesIngresados;

    /** Total de pacientes atendidos (salieron por ALTA) */
    private int totalPacientesAtendidos;

    /** Total de pacientes que abandonaron la cola */
    private int totalAbandonos;

    /** Total de citas perdidas (solo Consulta Externa) */
    private int totalCitasPerdidas;

    /** Suma acumulada de tiempos de espera para calcular promedio */
    private double sumaAcumuladaEspera;

    /** Máximo tamaño de cola registrado durante la simulación */
    private int maximoTamanioCola;

    /** Suma acumulada del tamaño de cola (para promedio ponderado por tiempo) */
    private double sumaAcumuladaTamanioCola;

    /** Tiempo de la última actualización de métricas */
    private double tiempoUltimaActualizacion;

    /** Número de veces que el área alcanzó saturación */
    private int vecesSaturada;

    // ── Constructor ───────────────────────────────────────────────────────────

    /**
     * Constructor principal.
     *
     * @param tipo                Tipo de área hospitalaria
     * @param nombre              Nombre descriptivo
     * @param capacidadSalaEspera Máximo de pacientes en cola simultáneamente
     */
    public AreaAtencion(TipoArea tipo, String nombre,
            int capacidadSalaEspera) {
        this.tipo                 = tipo;
        this.nombre               = nombre;
        this.capacidadSalaEspera  = capacidadSalaEspera;
        this.activa               = true;
        this.saturada             = false;

        // Inicializar recursos y camas
        this.recursos          = new Recurso[MAX_RECURSOS];
        this.contadorRecursos  = 0;
        this.camas             = new Cama[MAX_CAMAS];
        this.contadorCamas     = 0;

        // Inicializar cola circular
        this.colaEspera  = new Paciente[MAX_COLA];
        this.cabezaCola  = 0;
        this.colaCola    = 0;
        this.tamanioCola = 0;

        // Inicializar métricas
        this.totalPacientesIngresados  = 0;
        this.totalPacientesAtendidos   = 0;
        this.totalAbandonos            = 0;
        this.totalCitasPerdidas        = 0;
        this.sumaAcumuladaEspera       = 0.0;
        this.maximoTamanioCola         = 0;
        this.sumaAcumuladaTamanioCola  = 0.0;
        this.tiempoUltimaActualizacion = 0.0;
        this.vecesSaturada             = 0;
    }

    // ── Métodos de configuración ──────────────────────────────────────────────

    /**
     * Agrega un recurso (médico, consultorio) al área.
     *
     * @param recurso Recurso a agregar
     * @return true si se agregó correctamente
     */
    public boolean agregarRecurso(Recurso recurso) {
        if (contadorRecursos >= MAX_RECURSOS || recurso == null) return false;
        recursos[contadorRecursos++] = recurso;
        return true;
    }

    /**
     * Agrega una cama al área (solo aplica a Hospitalización).
     *
     * @param cama Cama a agregar
     * @return true si se agregó correctamente
     */
    public boolean agregarCama(Cama cama) {
        if (!tipo.requiereCamas()) return false;
        if (contadorCamas >= MAX_CAMAS || cama == null) return false;
        camas[contadorCamas++] = cama;
        return true;
    }

    // ── Gestión de la cola ────────────────────────────────────────────────────

    /**
     * Encola un paciente en la sala de espera del área.
     * Usa cola circular para eficiencia O(1).
     *
     * @param paciente     Paciente a encolar
     * @param tiempoActual Tiempo actual de la simulación
     * @return true si el paciente fue encolado, false si la cola está llena
     */
    public boolean encolar(Paciente paciente, double tiempoActual) {
        if (paciente == null) return false;
        if (tamanioCola >= capacidadSalaEspera || tamanioCola >= MAX_COLA) {
            // Cola llena — área saturada
            actualizarMetricasCola(tiempoActual);
            if (!saturada) {
                saturada = true;
                vecesSaturada++;
            }
            return false;
        }

        actualizarMetricasCola(tiempoActual);
        colaEspera[colaCola] = paciente;
        colaCola = (colaCola + 1) % MAX_COLA;
        tamanioCola++;

        if (tamanioCola > maximoTamanioCola) {
            maximoTamanioCola = tamanioCola;
        }

        saturada = false;
        totalPacientesIngresados++;
        return true;
    }

    /**
     * Desencola y devuelve el siguiente paciente según prioridad.
     * En Urgencias respeta la prioridad clínica (Prioridad.nivel).
     * En otras áreas es FIFO estricto.
     *
     * @param tiempoActual Tiempo actual de la simulación
     * @return Siguiente paciente, o null si la cola está vacía
     */
    public Paciente desencolar(double tiempoActual) {
        if (tamanioCola == 0) return null;

        actualizarMetricasCola(tiempoActual);

        Paciente siguiente;
        if (tipo == TipoArea.URGENCIAS) {
            siguiente = desencolarPorPrioridad();
        } else {
            siguiente = desencolarFIFO();
        }

        return siguiente;
    }

    /**
     * Desencola el paciente con mayor prioridad clínica (menor nivel numérico).
     * En caso de empate, se respeta el orden de llegada (FIFO).
     */
    private Paciente desencolarPorPrioridad() {
        int indiceMayorPrioridad = cabezaCola;
        int mejorNivel = colaEspera[cabezaCola].getPrioridad().getNivel();

        // Buscar el paciente con mejor prioridad en toda la cola
        int indice = cabezaCola;
        for (int i = 0; i < tamanioCola; i++) {
            int nivel = colaEspera[indice].getPrioridad().getNivel();
            if (nivel < mejorNivel) {
                mejorNivel = nivel;
                indiceMayorPrioridad = indice;
            }
            indice = (indice + 1) % MAX_COLA;
        }

        Paciente paciente = colaEspera[indiceMayorPrioridad];

        // Desplazar elementos para llenar el hueco
        int actual = indiceMayorPrioridad;
        for (int i = 0; i < tamanioCola - 1; i++) {
            int siguiente = (actual + 1) % MAX_COLA;
            colaEspera[actual] = colaEspera[siguiente];
            actual = siguiente;
        }
        colaCola = (colaCola - 1 + MAX_COLA) % MAX_COLA;
        tamanioCola--;

        return paciente;
    }

    /**
     * Desencola el primer paciente en orden FIFO.
     */
    private Paciente desencolarFIFO() {
        Paciente paciente = colaEspera[cabezaCola];
        colaEspera[cabezaCola] = null;
        cabezaCola = (cabezaCola + 1) % MAX_COLA;
        tamanioCola--;
        return paciente;
    }

    /**
     * Consulta el siguiente paciente sin desencolarlo.
     *
     * @return Referencia al primer paciente, null si la cola está vacía
     */
    public Paciente verSiguiente() {
        if (tamanioCola == 0) return null;
        return colaEspera[cabezaCola];
    }

    // ── Gestión de recursos ───────────────────────────────────────────────────

    /**
     * Busca y devuelve el primer recurso disponible del área.
     *
     * @return Recurso disponible, o null si todos están ocupados
     */
    public Recurso getRecursoDisponible() {
        for (int i = 0; i < contadorRecursos; i++) {
            if (recursos[i].hayDisponible()) return recursos[i];
        }
        return null;
    }

    /**
     * Busca y devuelve la primera cama libre del área.
     *
     * @return Cama libre, o null si todas están ocupadas o en limpieza
     */
    public Cama getCamaLibre() {
        for (int i = 0; i < contadorCamas; i++) {
            if (camas[i].estaLibre()) return camas[i];
        }
        return null;
    }

    /**
     * @return true si hay al menos un recurso disponible
     */
    public boolean hayRecursoDisponible() {
        return getRecursoDisponible() != null;
    }

    /**
     * @return true si hay al menos una cama libre
     */
    public boolean hayCamaDisponible() {
        return getCamaLibre() != null;
    }

    /**
     * Cuenta las camas libres actualmente.
     *
     * @return Número de camas en estado LIBRE
     */
    public int getCamasLibres() {
        int count = 0;
        for (int i = 0; i < contadorCamas; i++) {
            if (camas[i].estaLibre()) count++;
        }
        return count;
    }

    /**
     * Cuenta las camas ocupadas actualmente.
     *
     * @return Número de camas en estado OCUPADA
     */
    public int getCamasOcupadas() {
        int count = 0;
        for (int i = 0; i < contadorCamas; i++) {
            if (camas[i].estaOcupada()) count++;
        }
        return count;
    }

    // ── Métricas ──────────────────────────────────────────────────────────────

    /**
     * Actualiza el acumulador del tamaño de cola ponderado por tiempo.
     * Debe llamarse antes de cada cambio en el tamaño de la cola.
     *
     * @param tiempoActual Tiempo actual de la simulación
     */
    private void actualizarMetricasCola(double tiempoActual) {
        double delta = tiempoActual - tiempoUltimaActualizacion;
        if (delta > 0) {
            sumaAcumuladaTamanioCola += tamanioCola * delta;
        }
        tiempoUltimaActualizacion = tiempoActual;
    }

    /**
     * Registra el tiempo de espera de un paciente que fue atendido.
     *
     * @param tiempoEspera Tiempo que esperó el paciente en cola
     */
    public void registrarEspera(double tiempoEspera) {
        sumaAcumuladaEspera += tiempoEspera;
        totalPacientesAtendidos++;
    }

    /**
     * Registra un abandono de cola.
     */
    public void registrarAbandono() {
        totalAbandonos++;
    }

    /**
     * Registra una cita perdida (Consulta Externa).
     */
    public void registrarCitaPerdida() {
        totalCitasPerdidas++;
    }

    /**
     * Tiempo promedio de espera en cola.
     *
     * @return Promedio de espera, 0 si no hay pacientes atendidos
     */
    public double getTiempoPromedioEspera() {
        if (totalPacientesAtendidos == 0) return 0.0;
        return sumaAcumuladaEspera / totalPacientesAtendidos;
    }

    /**
     * Tamaño promedio de la cola ponderado por tiempo.
     *
     * @param tiempoTotalSimulacion Duración total de la simulación
     * @return Tamaño promedio de la cola (Ley de Little complementaria)
     */
    public double getTamanioPromedioCola(double tiempoTotalSimulacion) {
        if (tiempoTotalSimulacion <= 0) return 0.0;
        return sumaAcumuladaTamanioCola / tiempoTotalSimulacion;
    }

    /**
     * Porcentaje de ocupación hospitalaria (solo Hospitalización).
     *
     * @return Tasa de ocupación de camas en [0.0, 1.0]
     */
    public double getPorcentajeOcupacionCamas() {
        if (contadorCamas == 0) return 0.0;
        return (double) getCamasOcupadas() / contadorCamas;
    }

    /**
     * Probabilidad de saturación observada.
     * Proporción del tiempo en que el área estuvo saturada.
     *
     * @return Fracción de veces que se rechazó un paciente por cola llena
     */
    public double getProbabilidadSaturacion() {
        if (totalPacientesIngresados == 0) return 0.0;
        return (double) vecesSaturada / totalPacientesIngresados;
    }

    /**
     * Reinicia todas las métricas y el estado del área para
     * una nueva corrida de simulación.
     */
    public void reiniciar() {
        // Limpiar cola
        for (int i = 0; i < MAX_COLA; i++) colaEspera[i] = null;
        cabezaCola  = 0;
        colaCola    = 0;
        tamanioCola = 0;
        saturada    = false;

        // Reiniciar recursos
        for (int i = 0; i < contadorRecursos; i++) {
            recursos[i].reiniciarEstadisticas();
        }

        // Reiniciar camas
        for (int i = 0; i < contadorCamas; i++) {
            camas[i].reiniciarEstadisticas();
        }

        // Reiniciar métricas
        totalPacientesIngresados  = 0;
        totalPacientesAtendidos   = 0;
        totalAbandonos            = 0;
        totalCitasPerdidas        = 0;
        sumaAcumuladaEspera       = 0.0;
        maximoTamanioCola         = 0;
        sumaAcumuladaTamanioCola  = 0.0;
        tiempoUltimaActualizacion = 0.0;
        vecesSaturada             = 0;
    }

    // ── Getters ───────────────────────────────────────────────────────────────

    public TipoArea getTipo()               { return tipo; }
    public String getNombre()               { return nombre; }
    public boolean isActiva()               { return activa; }
    public boolean isSaturada()             { return saturada; }
    public int getTamanioCola()             { return tamanioCola; }
    public int getCapacidadSalaEspera()     { return capacidadSalaEspera; }
    public int getContadorRecursos()        { return contadorRecursos; }
    public int getContadorCamas()           { return contadorCamas; }
    public int getTotalPacientesIngresados(){ return totalPacientesIngresados; }
    public int getTotalPacientesAtendidos() { return totalPacientesAtendidos; }
    public int getTotalAbandonos()          { return totalAbandonos; }
    public int getTotalCitasPerdidas()      { return totalCitasPerdidas; }
    public int getMaximoTamanioCola()       { return maximoTamanioCola; }
    public int getVecesSaturada()           { return vecesSaturada; }

    public void setActiva(boolean activa)   { this.activa = activa; }

    public Recurso[] getRecursos()          { return recursos; }
    public Cama[] getCamas()                { return camas; }

    // ── toString ──────────────────────────────────────────────────────────────

    @Override
    public String toString() {
        return String.format(
            "AreaAtencion[tipo=%s, cola=%d/%d, recursos=%d, " +
            "camas=%d, atendidos=%d, saturada=%b]",
            tipo, tamanioCola, capacidadSalaEspera,
            contadorRecursos, contadorCamas,
            totalPacientesAtendidos, saturada
        );
    }
}