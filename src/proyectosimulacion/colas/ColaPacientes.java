package proyectosimulacion.colas;

import proyectosimulacion.modelo.Paciente;
import proyectosimulacion.modelo.TipoArea;

/**
 * Cola especializada para pacientes con lógica hospitalaria.
 *
 * Implementa dos modalidades de desencolado según el área:
 *   - FIFO estricto para Consulta Externa
 *   - Por prioridad clínica para Urgencias
 *
 * A diferencia de la cola interna de AreaAtencion que es estructural,
 * esta clase agrega lógica de negocio hospitalaria: estadísticas
 * individuales por paciente, control de capacidad con callbacks
 * y métricas de tiempo de espera acumuladas.

 */
public class ColaPacientes {

    // ── Constantes ────────────────────────────────────────────────────────────

    private static final int MAX_CAPACIDAD = 200;

    // ── Atributos ─────────────────────────────────────────────────────────────

    /** Área a la que pertenece esta cola */
    private final TipoArea area;

    /** Capacidad máxima de la cola */
    private final int capacidadMaxima;

    /** Arreglo circular de pacientes */
    private Paciente[] pacientes;
    private int cabeza;
    private int cola;
    private int tamanio;

    // ── Métricas ──────────────────────────────────────────────────────────────

    private long totalIngresados;
    private long totalAtendidos;
    private long totalRechazados;
    private double sumaAcumuladaEspera;
    private int maximoTamanio;
    private double sumaAcumuladaTamanio;
    private double tiempoUltimoCambio;

    // ── Constructor ───────────────────────────────────────────────────────────

    /**
     * @param area           Área hospitalaria de la cola
     * @param capacidadMaxima Máximo de pacientes simultáneos en espera
     */
    public ColaPacientes(TipoArea area, int capacidadMaxima) {
        if (capacidadMaxima <= 0 || capacidadMaxima > MAX_CAPACIDAD) {
            throw new IllegalArgumentException(
                "Capacidad fuera de rango [1, " + MAX_CAPACIDAD + "]."
            );
        }
        this.area            = area;
        this.capacidadMaxima = capacidadMaxima;
        this.pacientes       = new Paciente[capacidadMaxima];
        this.cabeza          = 0;
        this.cola            = 0;
        this.tamanio         = 0;

        this.totalIngresados        = 0;
        this.totalAtendidos         = 0;
        this.totalRechazados        = 0;
        this.sumaAcumuladaEspera    = 0.0;
        this.maximoTamanio          = 0;
        this.sumaAcumuladaTamanio   = 0.0;
        this.tiempoUltimoCambio     = 0.0;
    }

    // ── Operaciones principales ───────────────────────────────────────────────

    /**
     * Encola un paciente si hay capacidad disponible.
     *
     * @param paciente     Paciente a encolar
     * @param tiempoActual Tiempo simulado actual
     * @return true si fue encolado, false si la cola está llena
     */
    public boolean encolar(Paciente paciente, double tiempoActual) {
        if (paciente == null) return false;
        if (tamanio >= capacidadMaxima) {
            totalRechazados++;
            return false;
        }

        actualizarAcumulador(tiempoActual);
        pacientes[cola] = paciente;
        cola = (cola + 1) % capacidadMaxima;
        tamanio++;
        totalIngresados++;

        if (tamanio > maximoTamanio) maximoTamanio = tamanio;
        return true;
    }

    /**
     * Desencola el siguiente paciente según la modalidad del área.
     * Urgencias: por prioridad clínica.
     * Otras áreas: FIFO estricto.
     *
     * @param tiempoActual Tiempo simulado actual
     * @return Siguiente paciente, o null si la cola está vacía
     */
    public Paciente desencolar(double tiempoActual) {
        if (tamanio == 0) return null;

        actualizarAcumulador(tiempoActual);

        Paciente siguiente = area == TipoArea.URGENCIAS
            ? desencolarPorPrioridad()
            : desencolarFIFO();

        if (siguiente != null) {
            totalAtendidos++;
            sumaAcumuladaEspera += siguiente.getTiempoEspera();
        }
        return siguiente;
    }

    /**
     * Consulta el siguiente paciente sin desencolarlo.
     *
     * @return Referencia al primer paciente, null si está vacía
     */
    public Paciente verSiguiente() {
        if (tamanio == 0) return null;
        return pacientes[cabeza];
    }

    // ── Modalidades de desencolado ────────────────────────────────────────────

    /**
     * FIFO estricto — extrae el paciente más antiguo.
     */
    private Paciente desencolarFIFO() {
        Paciente p = pacientes[cabeza];
        pacientes[cabeza] = null;
        cabeza = (cabeza + 1) % capacidadMaxima;
        tamanio--;
        return p;
    }

    /**
     * Por prioridad clínica — extrae el paciente con mayor prioridad
     * (menor nivel numérico). En caso de empate respeta orden FIFO.
     */
    private Paciente desencolarPorPrioridad() {
        int indiceMejor = cabeza;
        int mejorNivel  = pacientes[cabeza].getPrioridad().getNivel();

        int idx = cabeza;
        for (int i = 0; i < tamanio; i++) {
            int nivel = pacientes[idx].getPrioridad().getNivel();
            if (nivel < mejorNivel) {
                mejorNivel   = nivel;
                indiceMejor  = idx;
            }
            idx = (idx + 1) % capacidadMaxima;
        }

        Paciente p = pacientes[indiceMejor];

        // Desplazar para llenar el hueco
        int actual = indiceMejor;
        for (int i = 0; i < tamanio - 1; i++) {
            int siguiente = (actual + 1) % capacidadMaxima;
            pacientes[actual] = pacientes[siguiente];
            actual = siguiente;
        }
        pacientes[(cabeza + tamanio - 1) % capacidadMaxima] = null;
        cola = (cola - 1 + capacidadMaxima) % capacidadMaxima;
        tamanio--;

        return p;
    }

    // ── Consultas de estado ───────────────────────────────────────────────────

    public boolean estaVacia()   { return tamanio == 0; }
    public boolean estaLlena()   { return tamanio >= capacidadMaxima; }
    public int getTamanio()      { return tamanio; }
    public int getCapacidad()    { return capacidadMaxima; }

    // ── Métricas ──────────────────────────────────────────────────────────────

    /**
     * Actualiza el acumulador ponderado por tiempo del tamaño de cola.
     */
    private void actualizarAcumulador(double tiempoActual) {
        double delta = tiempoActual - tiempoUltimoCambio;
        if (delta > 0) sumaAcumuladaTamanio += tamanio * delta;
        tiempoUltimoCambio = tiempoActual;
    }

    public double getTiempoPromedioEspera() {
        if (totalAtendidos == 0) return 0.0;
        return sumaAcumuladaEspera / totalAtendidos;
    }

    public double getTamanioPromedio(double tiempoTotal) {
        if (tiempoTotal <= 0) return 0.0;
        return sumaAcumuladaTamanio / tiempoTotal;
    }

    public double getTasaRechazo() {
        if (totalIngresados + totalRechazados == 0) return 0.0;
        return (double) totalRechazados / (totalIngresados + totalRechazados);
    }

    /**
     * Reinicia la cola y sus estadísticas.
     */
    public void reiniciar() {
        for (int i = 0; i < capacidadMaxima; i++) pacientes[i] = null;
        cabeza = 0; cola = 0; tamanio = 0;
        totalIngresados = 0; totalAtendidos = 0; totalRechazados = 0;
        sumaAcumuladaEspera = 0.0; maximoTamanio = 0;
        sumaAcumuladaTamanio = 0.0; tiempoUltimoCambio = 0.0;
    }

    // ── Getters ───────────────────────────────────────────────────────────────

    public TipoArea getArea()              { return area; }
    public long getTotalIngresados()       { return totalIngresados; }
    public long getTotalAtendidos()        { return totalAtendidos; }
    public long getTotalRechazados()       { return totalRechazados; }
    public int getMaximoTamanio()          { return maximoTamanio; }

    @Override
    public String toString() {
        return String.format(
            "ColaPacientes[area=%s, tamanio=%d/%d, " +
            "ingresados=%d, atendidos=%d, rechazados=%d]",
            area, tamanio, capacidadMaxima,
            totalIngresados, totalAtendidos, totalRechazados
        );
    }
}