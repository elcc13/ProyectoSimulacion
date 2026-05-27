package proyectosimulacion.nucleo;

/**
 * Cola de prioridad implementada como min-heap binario para gestionar
 * los eventos del simulador de eventos discretos (DES).
 *
 * Principio del min-heap:
 *   El evento con menor tiempo simulado siempre está en la raíz.
 *   Esto garantiza que MotorSimulacion siempre procese el evento
 *   más próximo en el tiempo sin necesidad de buscar en toda la cola.
 *
 * Implementación sin librerías externas:
 *   No usa PriorityQueue de Java ni ninguna estructura de la API estándar.
 *   El heap se implementa sobre un arreglo donde para un nodo en
 *   posición i:
 *     - Hijo izquierdo: 2*i + 1
 *     - Hijo derecho:   2*i + 2
 *     - Padre:          (i - 1) / 2
 *
 * Complejidad:
 *   - encolar():    O(log n)
 *   - desencolar(): O(log n)
 *   - verProximo(): O(1)
 *   - tamanio():    O(1)
 *
 * Comparación de eventos:
 *   Usa el método compareTo() de Evento, que ordena por:
 *   1. Tiempo simulado (menor primero)
 *   2. Prioridad del TipoEvento (desempate)
 *   3. ID de creación (determinismo total)
 *
 */
public class ColaPrioridad {

    // ── Constantes ────────────────────────────────────────────────────────────

    /** Capacidad inicial del heap */
    private static final int CAPACIDAD_INICIAL = 256;

    /** Factor de crecimiento cuando se llena el arreglo */
    private static final int FACTOR_CRECIMIENTO = 2;

    // ── Atributos ─────────────────────────────────────────────────────────────

    /** Arreglo interno del heap */
    private Evento[] heap;

    /** Número de eventos actualmente en la cola */
    private int tamanio;

    /** Capacidad actual del arreglo */
    private int capacidad;

    // ── Estadísticas ──────────────────────────────────────────────────────────

    /** Total de eventos encolados durante toda la simulación */
    private long totalEncolados;

    /** Total de eventos desencolados durante toda la simulación */
    private long totalDesencolados;

    /** Máximo tamaño alcanzado por la cola durante la simulación */
    private int maximoTamanio;

    // ── Constructor ───────────────────────────────────────────────────────────

    /**
     * Constructor con capacidad inicial por defecto.
     */
    public ColaPrioridad() {
        this.capacidad  = CAPACIDAD_INICIAL;
        this.heap       = new Evento[capacidad];
        this.tamanio    = 0;

        this.totalEncolados    = 0;
        this.totalDesencolados = 0;
        this.maximoTamanio     = 0;
    }

    /**
     * Constructor con capacidad inicial personalizada.
     * Útil cuando se conoce aproximadamente el número de eventos.
     *
     * @param capacidadInicial Capacidad inicial del heap
     */
    public ColaPrioridad(int capacidadInicial) {
        if (capacidadInicial <= 0) {
            throw new IllegalArgumentException(
                "La capacidad inicial debe ser mayor que cero."
            );
        }
        this.capacidad  = capacidadInicial;
        this.heap       = new Evento[capacidad];
        this.tamanio    = 0;

        this.totalEncolados    = 0;
        this.totalDesencolados = 0;
        this.maximoTamanio     = 0;
    }

    // ── Operaciones principales ───────────────────────────────────────────────

    /**
     * Inserta un evento en la cola manteniendo la propiedad del heap.
     *
     * Algoritmo (sift-up / bubble-up):
     *   1. Insertar el evento al final del arreglo
     *   2. Comparar con su padre
     *   3. Si es menor que el padre, intercambiar
     *   4. Repetir desde el nuevo padre hasta la raíz o hasta
     *      que el padre sea menor o igual
     *
     * @param evento Evento a encolar
     */
    public void encolar(Evento evento) {
        if (evento == null) {
            throw new IllegalArgumentException(
                "No se puede encolar un evento nulo."
            );
        }

        // Expandir si es necesario
        if (tamanio >= capacidad) {
            expandir();
        }

        // Insertar al final
        heap[tamanio] = evento;
        tamanio++;
        totalEncolados++;

        // Actualizar máximo
        if (tamanio > maximoTamanio) {
            maximoTamanio = tamanio;
        }

        // Restaurar propiedad del heap (sift-up)
        siftUp(tamanio - 1);
    }

    /**
     * Extrae y devuelve el evento con menor tiempo simulado.
     *
     * Algoritmo (sift-down / bubble-down):
     *   1. Guardar la raíz (mínimo)
     *   2. Mover el último elemento a la raíz
     *   3. Reducir tamaño en 1
     *   4. Comparar raíz con sus hijos
     *   5. Intercambiar con el hijo menor si es menor que la raíz
     *   6. Repetir desde la nueva posición hasta una hoja o
     *      hasta que ambos hijos sean mayores o iguales
     *
     * @return Evento con menor tiempo, o null si la cola está vacía
     */
    public Evento desencolar() {
        if (tamanio == 0) return null;

        // Guardar el mínimo (raíz)
        Evento minimo = heap[0];

        // Mover el último al inicio
        heap[0] = heap[tamanio - 1];
        heap[tamanio - 1] = null;
        tamanio--;
        totalDesencolados++;

        // Restaurar propiedad del heap (sift-down)
        if (tamanio > 0) {
            siftDown(0);
        }

        return minimo;
    }

    /**
     * Consulta el próximo evento sin extraerlo de la cola.
     *
     * @return Evento con menor tiempo, o null si la cola está vacía
     */
    public Evento verProximo() {
        if (tamanio == 0) return null;
        return heap[0];
    }

    /**
     * Consulta el tiempo del próximo evento sin extraerlo.
     *
     * @return Tiempo del próximo evento, o Double.MAX_VALUE si está vacía
     */
    public double verTiempoProximo() {
        if (tamanio == 0) return Double.MAX_VALUE;
        return heap[0].getTiempo();
    }

    // ── Operaciones auxiliares ────────────────────────────────────────────────

    /**
     * @return true si la cola no contiene eventos
     */
    public boolean estaVacia() {
        return tamanio == 0;
    }

    /**
     * @return Número de eventos actualmente en la cola
     */
    public int getTamanio() {
        return tamanio;
    }

    /**
     * Vacía completamente la cola.
     * Mantiene las estadísticas acumuladas.
     */
    public void vaciar() {
        for (int i = 0; i < tamanio; i++) {
            heap[i] = null;
        }
        tamanio = 0;
    }

    /**
     * Reinicia la cola y sus estadísticas completamente.
     * Llamar entre simulaciones independientes.
     */
    public void reiniciar() {
        for (int i = 0; i < tamanio; i++) {
            heap[i] = null;
        }
        tamanio            = 0;
        totalEncolados     = 0;
        totalDesencolados  = 0;
        maximoTamanio      = 0;
    }

    // ── Algoritmos del heap ───────────────────────────────────────────────────

    /**
     * Sube el elemento en la posición dada hasta su lugar correcto.
     * Se usa después de insertar un nuevo elemento al final.
     *
     * @param indice Posición del elemento a subir
     */
    private void siftUp(int indice) {
        while (indice > 0) {
            int indicePadre = (indice - 1) / 2;

            // Si el elemento es menor que su padre, intercambiar
            if (heap[indice].compareTo(heap[indicePadre]) < 0) {
                intercambiar(indice, indicePadre);
                indice = indicePadre;
            } else {
                break; // Ya está en su lugar
            }
        }
    }

    /**
     * Baja el elemento en la posición dada hasta su lugar correcto.
     * Se usa después de extraer la raíz y reemplazarla con el último.
     *
     * @param indice Posición del elemento a bajar
     */
    private void siftDown(int indice) {
        while (true) {
            int hijoIzq    = 2 * indice + 1;
            int hijoDer    = 2 * indice + 2;
            int indiceMenor = indice;

            // Verificar hijo izquierdo
            if (hijoIzq < tamanio &&
                heap[hijoIzq].compareTo(heap[indiceMenor]) < 0) {
                indiceMenor = hijoIzq;
            }

            // Verificar hijo derecho
            if (hijoDer < tamanio &&
                heap[hijoDer].compareTo(heap[indiceMenor]) < 0) {
                indiceMenor = hijoDer;
            }

            // Si el menor es el propio nodo, ya está en su lugar
            if (indiceMenor == indice) break;

            intercambiar(indice, indiceMenor);
            indice = indiceMenor;
        }
    }

    /**
     * Intercambia dos elementos del heap.
     *
     * @param i Índice del primer elemento
     * @param j Índice del segundo elemento
     */
    private void intercambiar(int i, int j) {
        Evento temp = heap[i];
        heap[i]     = heap[j];
        heap[j]     = temp;
    }

    /**
     * Duplica la capacidad del arreglo interno cuando se llena.
     * Copia todos los elementos al nuevo arreglo.
     */
    private void expandir() {
        int nuevaCapacidad = capacidad * FACTOR_CRECIMIENTO;
        Evento[] nuevoHeap = new Evento[nuevaCapacidad];
        for (int i = 0; i < tamanio; i++) {
            nuevoHeap[i] = heap[i];
        }
        heap     = nuevoHeap;
        capacidad = nuevaCapacidad;
    }

    // ── Validación del heap (para pruebas) ────────────────────────────────────

    /**
     * Verifica que la propiedad del min-heap se cumple en toda la estructura.
     * Útil para pruebas y depuración — no llamar en producción.
     *
     * @return true si la propiedad del heap es válida
     */
    public boolean esHeapValido() {
        for (int i = 0; i < tamanio; i++) {
            int hijoIzq = 2 * i + 1;
            int hijoDer = 2 * i + 2;

            if (hijoIzq < tamanio &&
                heap[i].compareTo(heap[hijoIzq]) > 0) return false;

            if (hijoDer < tamanio &&
                heap[i].compareTo(heap[hijoDer]) > 0) return false;
        }
        return true;
    }

    // ── Getters de estadísticas ───────────────────────────────────────────────

    public long getTotalEncolados()    { return totalEncolados; }
    public long getTotalDesencolados() { return totalDesencolados; }
    public int getMaximoTamanio()      { return maximoTamanio; }
    public int getCapacidad()          { return capacidad; }

    // ── toString ──────────────────────────────────────────────────────────────

    @Override
    public String toString() {
        String proximoStr = tamanio > 0
            ? heap[0].toString()
            : "vacía";
        return String.format(
            "ColaPrioridad[tamanio=%d, capacidad=%d, " +
            "encolados=%d, desencolados=%d, maximo=%d, proximo=%s]",
            tamanio, capacidad,
            totalEncolados, totalDesencolados,
            maximoTamanio, proximoStr
        );
    }
}