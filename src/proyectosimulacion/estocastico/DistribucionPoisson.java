package proyectosimulacion.estocastico;

/**
 * Distribución de Poisson implementada mediante dos métodos según el valor de lambda.
 *
 * Fundamento matemático:
 *   Si X ~ Poisson(lambda), la probabilidad de observar k eventos es:
 *       P(X = k) = (e^(-lambda) * lambda^k) / k!,   k = 0, 1, 2, ...
 *
 *   Donde lambda > 0 es el número esperado de eventos en el intervalo.
 *
 * Métodos de generación implementados:
 *
 *   1) Método de Knuth (lambda <= 30):
 *      Basado en la relación entre Poisson y el proceso de Poisson continuo.
 *      Se generan U(0,1) sucesivos y se multiplican hasta caer bajo e^(-lambda).
 *      El número de U generados menos 1 sigue una distribución Poisson(lambda).
 *        - Algoritmo: mientras producto >= e^(-lambda), generar U y multiplicar
 *        - Intuitivo, exacto, eficiente para lambda pequeño
 *
 *   2) Aproximación Normal (lambda > 30):
 *      Para lambda grande, Poisson(lambda) ≈ Normal(lambda, sqrt(lambda))
 *      Se genera N(0,1) con Box-Muller y se transforma:
 *        X = round(lambda + sqrt(lambda) * Z),  Z ~ N(0,1)
 *      Se garantiza X >= 0 truncando en cero.
 *
 * Relación con el simulador:
 *   El proceso de Poisson modela las llegadas a Urgencias.
 *   Esta clase genera el NÚMERO de pacientes en un intervalo dado.
 *   Los TIEMPOS entre llegadas se generan con DistribucionExponencial(lambda).
 *   Ambas clases son complementarias y deben usarse con el mismo lambda.
 */
public class DistribucionPoisson {

    // ── Constantes ───────────────────────────────────────────────────────────

    /** Umbral para cambiar de método Knuth a aproximación Normal */
    private static final double UMBRAL_LAMBDA = 30.0;

    // ── Atributos ────────────────────────────────────────────────────────────

    /** Número esperado de eventos por intervalo de tiempo */
    private double lambda;

    /** Valor precalculado de e^(-lambda) para el método de Knuth */
    private double expNegLambda;

    /** Generador base de números U(0,1) */
    private GeneradorAleatorio generador;

    /** Contador de muestras generadas */
    private long muestrasGeneradas;

    /** Acumulador de suma para media muestral */
    private long sumaAcumulada;

    // ── Constructores ────────────────────────────────────────────────────────

    /**
     * Constructor principal.
     *
     * @param lambda    Tasa de eventos esperados por intervalo (lambda > 0)
     * @param generador Generador pseudoaleatorio compartido
     */
    public DistribucionPoisson(double lambda, GeneradorAleatorio generador) {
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
        this.expNegLambda = Math.exp(-lambda);
        this.muestrasGeneradas = 0;
        this.sumaAcumulada = 0;
    }

    /**
     * Constructor desde tasa por unidad de tiempo y longitud del intervalo.
     * Conveniente para especificar "X pacientes por hora en un intervalo de Y minutos".
     *
     * Ejemplo: 4 pacientes/hora en 30 minutos → lambda = 4 * (30/60) = 2
     *
     * @param tasaPorUnidad   Tasa de llegadas por unidad de tiempo
     * @param longitudIntervalo Longitud del intervalo en las mismas unidades
     * @param generador       Generador pseudoaleatorio compartido
     * @return Nueva instancia de DistribucionPoisson
     */
    public static DistribucionPoisson desdeTasa(
            double tasaPorUnidad,
            double longitudIntervalo,
            GeneradorAleatorio generador) {
        if (tasaPorUnidad <= 0 || longitudIntervalo <= 0) {
            throw new IllegalArgumentException(
                "La tasa y el intervalo deben ser positivos."
            );
        }
        return new DistribucionPoisson(tasaPorUnidad * longitudIntervalo, generador);
    }

    // ── Generación de muestras ───────────────────────────────────────────────

    /**
     * Genera el número de eventos en un intervalo ~ Poisson(lambda).
     *
     * Selecciona automáticamente el método según el valor de lambda:
     *   - lambda <= 30: Método de Knuth (exacto)
     *   - lambda >  30: Aproximación Normal (eficiente)
     *
     * @return Número entero no negativo de eventos
     */
    public int siguienteMuestra() {
        int k;
        if (lambda <= UMBRAL_LAMBDA) {
            k = metodoKnuth();
        } else {
            k = aproximacionNormal();
        }
        muestrasGeneradas++;
        sumaAcumulada += k;
        return k;
    }

    /**
     * Genera n muestras Poisson y las devuelve en un arreglo.
     *
     * @param n Cantidad de muestras
     * @return Arreglo con n valores enteros Poisson(lambda)
     */
    public int[] generarMuestras(int n) {
        if (n <= 0) {
            throw new IllegalArgumentException("n debe ser mayor que cero.");
        }
        int[] muestras = new int[n];
        for (int i = 0; i < n; i++) {
            muestras[i] = siguienteMuestra();
        }
        return muestras;
    }

    /**
     * Genera el número de llegadas esperadas en un subintervalo.
     * Escala lambda proporcionalmente al subintervalo dado.
     *
     * Ejemplo: si lambda=10 pacientes/hora y el subintervalo es 0.5 horas,
     * se usa lambda_efectivo = 5.
     *
     * @param fraccionIntervalo Proporción del intervalo base (0 < fraccion <= 1)
     * @return Número de llegadas en el subintervalo
     */
    public int llegadasEnSubintervalo(double fraccionIntervalo) {
        if (fraccionIntervalo <= 0 || fraccionIntervalo > 1) {
            throw new IllegalArgumentException(
                "La fracción debe estar en (0, 1]. Valor: " + fraccionIntervalo
            );
        }
        double lambdaEfectivo = lambda * fraccionIntervalo;
        double expEfectivo = Math.exp(-lambdaEfectivo);

        // Método Knuth con lambda efectivo local (no modifica el estado)
        double producto = generador.siguiente();
        int k = 0;
        while (producto >= expEfectivo) {
            producto *= generador.siguiente();
            k++;
        }
        return k;
    }

    // ── Métodos internos de generación ───────────────────────────────────────

    /**
     * Método de Knuth para Poisson con lambda <= 30.
     *
     * Algoritmo:
     *   1. Calcular límite L = e^(-lambda)
     *   2. Inicializar producto p = 1, contador k = 0
     *   3. Repetir:
     *        p = p * U(0,1)
     *        k = k + 1
     *      Mientras p >= L
     *   4. Devolver k - 1
     *
     * Fundamento: los tiempos de un proceso de Poisson son exponenciales,
     * y el producto de uniformes corresponde a la suma de exponenciales.
     *
     * @return Valor entero ~ Poisson(lambda)
     */
    private int metodoKnuth() {
        double producto = generador.siguiente();
        int k = 0;
        while (producto >= expNegLambda) {
            producto *= generador.siguiente();
            k++;
        }
        return k;
    }

    /**
     * Aproximación Normal para Poisson con lambda > 30.
     *
     * Para lambda grande: Poisson(lambda) ≈ Normal(lambda, sqrt(lambda))
     *
     * Se genera Z ~ N(0,1) usando Box-Muller simplificado (solo un valor),
     * luego se transforma: X = round(lambda + sqrt(lambda) * Z)
     * Se garantiza X >= 0.
     *
     * Nota: Box-Muller completo se implementa en DistribucionNormal.
     * Aquí se usa la versión mínima para no crear dependencia circular.
     *
     * @return Valor entero no negativo ~ Poisson(lambda) aproximado
     */
    private int aproximacionNormal() {
        // Box-Muller simplificado: genera un solo Z ~ N(0,1)
        double u1 = generador.siguiente();
        double u2 = generador.siguiente();

        // Protección contra log(0)
        if (u1 == 0.0) u1 = 1e-10;

        double z = Math.sqrt(-2.0 * Math.log(u1)) * Math.cos(2.0 * Math.PI * u2);

        // Transformar a Poisson aproximada
        int k = (int) Math.round(lambda + Math.sqrt(lambda) * z);

        // Truncar en cero (Poisson no puede ser negativa)
        return Math.max(0, k);
    }

    // ── Funciones de la distribución ─────────────────────────────────────────

    /**
     * Probabilidad puntual P(X = k) para la distribución Poisson(lambda).
     *   P(X = k) = (e^(-lambda) * lambda^k) / k!
     *
     * Implementada en escala logarítmica para evitar desbordamiento
     * con valores grandes de k:
     *   ln P(X=k) = -lambda + k*ln(lambda) - ln(k!)
     *
     * @param k Número de eventos (k >= 0)
     * @return Probabilidad P(X = k)
     */
    public double probabilidadPuntual(int k) {
        if (k < 0) return 0.0;
        // Usar escala log para evitar overflow en factorial
        double logP = -lambda + k * Math.log(lambda) - logFactorial(k);
        return Math.exp(logP);
    }

    /**
     * Probabilidad acumulada P(X <= k).
     * Suma P(X = i) para i = 0 hasta k.
     *
     * @param k Límite superior inclusivo
     * @return P(X <= k)
     */
    public double probabilidadAcumulada(int k) {
        if (k < 0) return 0.0;
        double suma = 0.0;
        for (int i = 0; i <= k; i++) {
            suma += probabilidadPuntual(i);
        }
        return Math.min(1.0, suma); // Corregir errores de redondeo
    }

    /**
     * Probabilidad de que lleguen más de k pacientes en el intervalo.
     *   P(X > k) = 1 - P(X <= k)
     *
     * Útil para calcular probabilidad de saturación del sistema.
     *
     * @param k Umbral de comparación
     * @return P(X > k)
     */
    public double probabilidadSaturacion(int k) {
        return 1.0 - probabilidadAcumulada(k);
    }

    /**
     * Logaritmo del factorial de n, calculado iterativamente.
     * Evita desbordamiento que ocurre con factorial directo para n > 20.
     *
     * @param n Entero no negativo
     * @return ln(n!)
     */
    private double logFactorial(int n) {
        double resultado = 0.0;
        for (int i = 2; i <= n; i++) {
            resultado += Math.log(i);
        }
        return resultado;
    }

    // ── Propiedades teóricas ─────────────────────────────────────────────────

    /**
     * @return Media teórica E[X] = lambda
     */
    public double getMediaTeorica() {
        return lambda;
    }

    /**
     * @return Varianza teórica Var[X] = lambda
     *         (propiedad única: media = varianza en Poisson)
     */
    public double getVarianzaTeorica() {
        return lambda;
    }

    /**
     * @return Desviación estándar teórica = sqrt(lambda)
     */
    public double getDesviacionTeorica() {
        return Math.sqrt(lambda);
    }

    // ── Estadísticas muestrales ──────────────────────────────────────────────

    /**
     * @return Media calculada sobre todas las muestras generadas
     */
    public double getMediaMuestral() {
        if (muestrasGeneradas == 0) return 0.0;
        return (double) sumaAcumulada / muestrasGeneradas;
    }

    /**
     * @return Total de muestras generadas con esta instancia
     */
    public long getMuestrasGeneradas() {
        return muestrasGeneradas;
    }

    /**
     * Reinicia contadores de estadísticas sin afectar lambda ni el generador.
     */
    public void reiniciarEstadisticas() {
        this.muestrasGeneradas = 0;
        this.sumaAcumulada = 0;
    }

    // ── Getters y Setters ────────────────────────────────────────────────────

    /**
     * @return Lambda actual de la distribución
     */
    public double getLambda() {
        return lambda;
    }

    /**
     * Actualiza lambda dinámicamente y recalcula e^(-lambda).
     * Permite modelar variaciones de tasa a lo largo del día
     * (ej: más llegadas en horas pico de urgencias).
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
        this.expNegLambda = Math.exp(-lambda);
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
            "DistribucionPoisson[lambda=%.4f, metodo=%s, " +
            "muestras=%d, mediaObservada=%.4f]",
            lambda,
            lambda <= UMBRAL_LAMBDA ? "Knuth" : "AproxNormal",
            muestrasGeneradas,
            getMediaMuestral()
        );
    }
}