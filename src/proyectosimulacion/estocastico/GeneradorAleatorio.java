package proyectosimulacion.estocastico;

/**
 * Generador de números pseudoaleatorios implementado mediante el algoritmo
 * Linear Congruential Generator (LCG).
 *
 * Fórmula: X(n+1) = (a * X(n) + c) mod m
 *
 * Constantes de Numerical Recipes (ampliamente validadas):
 *   a = 1664525
 *   c = 1013904223
 *   m = 2^32
 *
 * Esta clase es la base de TODAS las distribuciones del sistema.
 * No utiliza ninguna librería externa para generación aleatoria.
 */
public class GeneradorAleatorio {

    // ── Constantes del LCG (Numerical Recipes) ──────────────────────────────
    private static final long A = 1664525L;
    private static final long C = 1013904223L;
    private static final long M = 4294967296L; // 2^32

    // ── Estado interno ───────────────────────────────────────────────────────
    private long semilla;
    private long semillaOriginal;
    private long contadorLlamadas;

    // ── Constructores ────────────────────────────────────────────────────────

    /**
     * Constructor con semilla personalizada.
     * Usar semillas distintas para simulaciones independientes.
     *
     * @param semilla Valor inicial del generador
     */
    public GeneradorAleatorio(long semilla) {
        this.semilla = semilla;
        this.semillaOriginal = semilla;
        this.contadorLlamadas = 0;
    }

    /**
     * Constructor con semilla basada en tiempo del sistema.
     * Útil cuando no se requiere reproducibilidad.
     */
    public GeneradorAleatorio() {
        this(System.currentTimeMillis());
    }

    // ── Método principal ─────────────────────────────────────────────────────

    /**
     * Genera el siguiente número pseudoaleatorio uniforme en [0, 1).
     *
     * Este es el método base del que derivan TODAS las distribuciones.
     * La transformada inversa, Box-Muller y aceptación-rechazo
     * consumen únicamente este método.
     *
     * @return Número en el intervalo [0.0, 1.0)
     */
    public double siguiente() {
        semilla = (A * semilla + C) % M;
        contadorLlamadas++;
        return (double) semilla / (double) M;
    }

    /**
     * Genera un arreglo de n números uniformes en [0, 1).
     * Útil para métodos que requieren múltiples valores a la vez
     * como Box-Muller (necesita 2 valores por par).
     *
     * @param n Cantidad de números a generar
     * @return Arreglo de doubles en [0.0, 1.0)
     */
    public double[] siguienteN(int n) {
        double[] valores = new double[n];
        for (int i = 0; i < n; i++) {
            valores[i] = siguiente();
        }
        return valores;
    }

    /**
     * Genera un entero uniformemente distribuido en [minimo, maximo].
     *
     * @param minimo Límite inferior inclusivo
     * @param maximo Límite superior inclusivo
     * @return Entero en [minimo, maximo]
     */
    public int siguienteEntero(int minimo, int maximo) {
        if (minimo > maximo) {
            throw new IllegalArgumentException(
                "El mínimo no puede ser mayor que el máximo: " + minimo + " > " + maximo
            );
        }
        return minimo + (int) (siguiente() * (maximo - minimo + 1));
    }

    /**
     * Genera un double uniformemente distribuido en [minimo, maximo).
     *
     * @param minimo Límite inferior
     * @param maximo Límite superior
     * @return Double en [minimo, maximo)
     */
    public double siguienteUniforme(double minimo, double maximo) {
        if (minimo >= maximo) {
            throw new IllegalArgumentException(
                "El mínimo debe ser menor que el máximo."
            );
        }
        return minimo + siguiente() * (maximo - minimo);
    }

    // ── Control de semilla y reproducibilidad ────────────────────────────────

    /**
     * Reinicia el generador a su semilla original.
     * Permite reproducir exactamente la misma secuencia de números.
     * Útil para validación y comparación de escenarios.
     */
    public void reiniciar() {
        this.semilla = this.semillaOriginal;
        this.contadorLlamadas = 0;
    }

    /**
     * Establece una nueva semilla y reinicia el generador.
     *
     * @param nuevaSemilla Nueva semilla a utilizar
     */
    public void establecerSemilla(long nuevaSemilla) {
        this.semilla = nuevaSemilla;
        this.semillaOriginal = nuevaSemilla;
        this.contadorLlamadas = 0;
    }

    /**
     * Avanza el generador n pasos sin guardar los valores.
     * Útil para crear generadores "independientes" a partir de uno base,
     * separando sus secuencias en el espacio de estados.
     *
     * @param n Número de pasos a saltar
     */
    public void saltar(long n) {
        for (long i = 0; i < n; i++) {
            semilla = (A * semilla + C) % M;
        }
        contadorLlamadas += n;
    }

    /**
     * Crea un nuevo GeneradorAleatorio independiente derivado de este.
     * El nuevo generador comienza desde la posición actual + offset,
     * garantizando secuencias no superpuestas para simulaciones paralelas.
     *
     * @param offset Separación en pasos respecto al estado actual
     * @return Nuevo generador independiente
     */
    public GeneradorAleatorio crearDerivado(long offset) {
        GeneradorAleatorio derivado = new GeneradorAleatorio(this.semilla);
        derivado.saltar(offset);
        return derivado;
    }

    // ── Getters de estado ────────────────────────────────────────────────────

    /**
     * @return Semilla original con la que fue creado el generador
     */
    public long getSemillaOriginal() {
        return semillaOriginal;
    }

    /**
     * @return Estado actual interno (semilla corriente)
     */
    public long getSemillaActual() {
        return semilla;
    }

    /**
     * @return Número total de valores generados desde creación o último reinicio
     */
    public long getContadorLlamadas() {
        return contadorLlamadas;
    }

    // ── Utilidades ───────────────────────────────────────────────────────────

    /**
     * Prueba básica de uniformidad: genera n muestras y verifica
     * que la media esté cerca de 0.5 (esperado para U[0,1]).
     *
     * @param n Tamaño de la muestra
     * @return Media de los n valores generados
     */
    public double probarMedia(int n) {
        double suma = 0.0;
        for (int i = 0; i < n; i++) {
            suma += siguiente();
        }
        return suma / n;
    }

    @Override
    public String toString() {
        return String.format(
            "GeneradorAleatorio[semillaOriginal=%d, semillaActual=%d, llamadas=%d]",
            semillaOriginal, semilla, contadorLlamadas
        );
    }
}