package proyectosimulacion.estocastico;

/**
 * Distribución Exponencial implementada mediante Transformada Inversa.
 *
 * Fundamento matemático:
 *   Si X ~ Exp(lambda), su función de densidad es:
 *       f(x) = lambda * e^(-lambda * x),  x >= 0
 *
 *   Su función de distribución acumulada (CDF) es:
 *       F(x) = 1 - e^(-lambda * x)
 *
 *   Aplicando transformada inversa:
 *       U = F(X)  =>  X = F^(-1)(U) = -ln(1 - U) / lambda
 *
 *   Como U ~ U(0,1), entonces (1 - U) ~ U(0,1) también,
 *   por lo que se simplifica a:
 *       X = -ln(U) / lambda
 *
 * Usos en el simulador hospitalario:
 *   - Tiempos entre llegadas de pacientes a Urgencias (proceso de Poisson)
 *   - Duración de estancia en hospitalización
 *   - Tiempos de liberación de camas
 *   - Tiempos de permanencia en observación
 *
 * Parámetro:
 *   lambda > 0  →  tasa de ocurrencia (eventos por unidad de tiempo)
 *   media = 1 / lambda  (minutos, horas, según la escala usada)
 */
public class DistribucionExponencial {

    // ── Atributos ────────────────────────────────────────────────────────────

    /** Tasa lambda: número esperado de eventos por unidad de tiempo */
    private double lambda;

    /** Generador base de números U(0,1) */
    private GeneradorAleatorio generador;

    /** Contador de muestras generadas (para estadísticas internas) */
    private long muestrasGeneradas;

    /** Acumulador para calcular media muestral */
    private double sumaAcumulada;

    // ── Constructores ────────────────────────────────────────────────────────

    /**
     * Constructor principal.
     *
     * @param lambda     Tasa de la distribución (lambda > 0)
     * @param generador  Generador de números pseudoaleatorios compartido
     */
    public DistribucionExponencial(double lambda, GeneradorAleatorio generador) {
        if (lambda <= 0) {
            throw new IllegalArgumentException(
                "Lambda debe ser mayor que cero. Valor recibido: " + lambda
            );
        }
        if (generador == null) {
            throw new IllegalArgumentException(
                "El generador no puede ser nulo."
            );
        }
        this.lambda = lambda;
        this.generador = generador;
        this.muestrasGeneradas = 0;
        this.sumaAcumulada = 0.0;
    }

    /**
     * Constructor alternativo usando la media directamente.
     * Conveniente cuando se conoce el tiempo promedio (ej: 30 min de espera).
     *
     * @param generador  Generador de números pseudoaleatorios
     * @param media      Tiempo promedio en la unidad de tiempo elegida (media > 0)
     */
    public static DistribucionExponencial desdeMedia(
            double media, GeneradorAleatorio generador) {
        if (media <= 0) {
            throw new IllegalArgumentException(
                "La media debe ser mayor que cero. Valor recibido: " + media
            );
        }
        return new DistribucionExponencial(1.0 / media, generador);
    }

    // ── Generación de muestras ───────────────────────────────────────────────

    /**
     * Genera una muestra aleatoria con distribución Exp(lambda).
     *
     * Método: Transformada Inversa
     *   X = -ln(U) / lambda,  donde U ~ U(0,1)
     *
     * Se agrega un pequeño epsilon para evitar ln(0) si U = 0,
     * lo cual es extremadamente raro pero posible con el LCG.
     *
     * @return Valor positivo distribuido exponencialmente
     */
    public double siguienteMuestra() {
        double u = generador.siguiente();

        // Protección contra ln(0): si u es exactamente 0, se ajusta
        if (u == 0.0) {
            u = 1e-10;
        }

        double muestra = -Math.log(u) / lambda;

        // Actualizar estadísticas internas
        muestrasGeneradas++;
        sumaAcumulada += muestra;

        return muestra;
    }

    /**
     * Genera n muestras y las devuelve en un arreglo.
     *
     * @param n Cantidad de muestras
     * @return Arreglo con n valores exponenciales
     */
    public double[] generarMuestras(int n) {
        if (n <= 0) {
            throw new IllegalArgumentException("n debe ser mayor que cero.");
        }
        double[] muestras = new double[n];
        for (int i = 0; i < n; i++) {
            muestras[i] = siguienteMuestra();
        }
        return muestras;
    }

    /**
     * Genera el tiempo hasta el próximo evento en un proceso de Poisson.
     * Es funcionalmente idéntico a siguienteMuestra(), pero semánticamente
     * más claro cuando se usa para modelar llegadas.
     *
     * @return Tiempo de espera hasta el siguiente evento
     */
    public double tiempoHastaProximoEvento() {
        return siguienteMuestra();
    }

    // ── Funciones de la distribución ─────────────────────────────────────────

    /**
     * Función de densidad de probabilidad (PDF) evaluada en x.
     *   f(x) = lambda * e^(-lambda * x)
     *
     * @param x Punto de evaluación (x >= 0)
     * @return Densidad en x
     */
    public double pdf(double x) {
        if (x < 0) return 0.0;
        return lambda * Math.exp(-lambda * x);
    }

    /**
     * Función de distribución acumulada (CDF) evaluada en x.
     *   F(x) = 1 - e^(-lambda * x)
     *
     * @param x Punto de evaluación (x >= 0)
     * @return Probabilidad acumulada P(X <= x)
     */
    public double cdf(double x) {
        if (x < 0) return 0.0;
        return 1.0 - Math.exp(-lambda * x);
    }

    /**
     * Probabilidad de que el tiempo sea mayor que t.
     * Propiedad de falta de memoria: P(X > t) = e^(-lambda * t)
     *
     * Muy útil para calcular probabilidad de esperas largas.
     *
     * @param t Umbral de tiempo
     * @return P(X > t)
     */
    public double probabilidadMayorQue(double t) {
        if (t < 0) return 1.0;
        return Math.exp(-lambda * t);
    }

    /**
     * Probabilidad de que el tiempo esté entre a y b.
     *   P(a <= X <= b) = F(b) - F(a)
     *
     * @param a Límite inferior
     * @param b Límite superior
     * @return P(a <= X <= b)
     */
    public double probabilidadEntre(double a, double b) {
        if (a > b) {
            throw new IllegalArgumentException("a debe ser <= b");
        }
        return cdf(b) - cdf(a);
    }

    // ── Propiedades teóricas ─────────────────────────────────────────────────

    /**
     * @return Media teórica de la distribución: E[X] = 1 / lambda
     */
    public double getMediaTeorica() {
        return 1.0 / lambda;
    }

    /**
     * @return Varianza teórica: Var[X] = 1 / lambda^2
     */
    public double getVarianzaTeorica() {
        return 1.0 / (lambda * lambda);
    }

    /**
     * @return Desviación estándar teórica: sigma = 1 / lambda
     */
    public double getDesviacionTeorica() {
        return 1.0 / lambda;
    }

    // ── Estadísticas muestrales acumuladas ───────────────────────────────────

    /**
     * @return Media calculada sobre todas las muestras generadas hasta ahora
     */
    public double getMediaMuestral() {
        if (muestrasGeneradas == 0) return 0.0;
        return sumaAcumulada / muestrasGeneradas;
    }

    /**
     * @return Número total de muestras generadas con esta instancia
     */
    public long getMuestrasGeneradas() {
        return muestrasGeneradas;
    }

    /**
     * Reinicia los contadores de estadísticas muestrales.
     * No afecta al generador ni a lambda.
     */
    public void reiniciarEstadisticas() {
        this.muestrasGeneradas = 0;
        this.sumaAcumulada = 0.0;
    }

    // ── Getters y Setters ────────────────────────────────────────────────────

    /**
     * @return Tasa lambda actual
     */
    public double getLambda() {
        return lambda;
    }

    /**
     * Actualiza lambda dinámicamente.
     * Útil para modelar variaciones en la tasa de llegadas por hora del día.
     *
     * @param lambda Nueva tasa (lambda > 0)
     */
    public void setLambda(double lambda) {
        if (lambda <= 0) {
            throw new IllegalArgumentException(
                "Lambda debe ser mayor que cero."
            );
        }
        this.lambda = lambda;
    }

    /**
     * @return El generador pseudoaleatorio asociado
     */
    public GeneradorAleatorio getGenerador() {
        return generador;
    }

    // ── toString ─────────────────────────────────────────────────────────────

    @Override
    public String toString() {
        return String.format(
            "DistribucionExponencial[lambda=%.4f, media=%.4f, " +
            "muestras=%d, mediaObservada=%.4f]",
            lambda, getMediaTeorica(), muestrasGeneradas, getMediaMuestral()
        );
    }
}