package proyectosimulacion.metricas;

/**
 * Representa un intervalo de confianza calculado sobre una métrica
 * de la simulación.
 *
 * Fundamento matemático:
 *   Dado un conjunto de n observaciones con media muestral X̄
 *   y desviación estándar muestral s, el intervalo de confianza
 *   al nivel (1-α) es:
 *
 *       IC = X̄ ± t(α/2, n-1) * (s / sqrt(n))
 *
 *   Donde t(α/2, n-1) es el valor crítico de la distribución t
 *   de Student con n-1 grados de libertad.
 *
 *   Para n >= 30 se aproxima con la normal estándar:
 *       z(0.025) = 1.96  para 95% de confianza
 *       z(0.005) = 2.576 para 99% de confianza
 *
 * Uso en el simulador:
 *   Cada métrica relevante (tiempo de espera promedio, utilización,
 *   tamaño de cola, etc.) genera un IntervaloConfianza al ejecutar
 *   múltiples corridas independientes.
 */
public class IntervaloConfianza {

    // ── Valores críticos t de Student aproximados ─────────────────────────────

    /** Valor crítico para 90% de confianza (z = 1.645) */
    public static final double Z_90 = 1.645;

    /** Valor crítico para 95% de confianza (z = 1.960) */
    public static final double Z_95 = 1.960;

    /** Valor crítico para 99% de confianza (z = 2.576) */
    public static final double Z_99 = 2.576;

    // ── Atributos ─────────────────────────────────────────────────────────────

    /** Nombre de la métrica sobre la que se calculó el intervalo */
    private final String nombreMetrica;

    /** Media muestral de las observaciones */
    private final double media;

    /** Desviación estándar muestral */
    private final double desviacionEstandar;

    /** Error estándar de la media: s / sqrt(n) */
    private final double errorEstandar;

    /** Margen de error: z * errorEstandar */
    private final double margenError;

    /** Límite inferior del intervalo */
    private final double limiteInferior;

    /** Límite superior del intervalo */
    private final double limiteSuperior;

    /** Nivel de confianza en [0.0, 1.0] (ej: 0.95 para 95%) */
    private final double nivelConfianza;

    /** Número de observaciones usadas */
    private final int n;

    /** Valor crítico usado (z o t según n) */
    private final double valorCritico;

    // ── Constructor principal ─────────────────────────────────────────────────

    /**
     * Constructor completo.
     *
     * @param nombreMetrica    Nombre de la métrica
     * @param media            Media muestral
     * @param desviacionEstandar Desviación estándar muestral
     * @param n                Número de observaciones
     * @param nivelConfianza   Nivel de confianza (0.90, 0.95 o 0.99)
     */
    public IntervaloConfianza(String nombreMetrica, double media,
            double desviacionEstandar, int n, double nivelConfianza) {

        this.nombreMetrica     = nombreMetrica;
        this.media             = media;
        this.desviacionEstandar = desviacionEstandar;
        this.n                 = n;
        this.nivelConfianza    = nivelConfianza;

        // Seleccionar valor crítico según nivel de confianza y tamaño muestral
        this.valorCritico = seleccionarValorCritico(nivelConfianza, n);

        // Calcular error estándar y margen
        this.errorEstandar  = n > 1
            ? desviacionEstandar / Math.sqrt(n) : desviacionEstandar;
        this.margenError    = valorCritico * errorEstandar;
        this.limiteInferior = media - margenError;
        this.limiteSuperior = media + margenError;
    }

    /**
     * Constructor con nivel de confianza del 95% por defecto.
     *
     * @param nombreMetrica    Nombre de la métrica
     * @param media            Media muestral
     * @param desviacionEstandar Desviación estándar muestral
     * @param n                Número de observaciones
     */
    public IntervaloConfianza(String nombreMetrica, double media,
            double desviacionEstandar, int n) {
        this(nombreMetrica, media, desviacionEstandar, n, 0.95);
    }

    // ── Métodos de fábrica ────────────────────────────────────────────────────

    /**
     * Crea un intervalo de confianza a partir de un arreglo de observaciones.
     * Calcula internamente la media y desviación estándar.
     *
     * @param nombreMetrica  Nombre de la métrica
     * @param observaciones  Arreglo de valores observados
     * @param nivelConfianza Nivel de confianza
     * @return IntervaloConfianza calculado
     */
    public static IntervaloConfianza desdeObservaciones(
            String nombreMetrica, double[] observaciones,
            double nivelConfianza) {

        if (observaciones == null || observaciones.length == 0) {
            return new IntervaloConfianza(nombreMetrica, 0, 0, 0,
                    nivelConfianza);
        }

        int n = observaciones.length;
        double suma = 0.0;
        for (double v : observaciones) suma += v;
        double media = suma / n;

        double sumaVarianza = 0.0;
        for (double v : observaciones) {
            sumaVarianza += (v - media) * (v - media);
        }
        double desviacion = n > 1
            ? Math.sqrt(sumaVarianza / (n - 1)) : 0.0;

        return new IntervaloConfianza(nombreMetrica, media,
                desviacion, n, nivelConfianza);
    }

    /**
     * Crea un intervalo de confianza al 95% desde observaciones.
     *
     * @param nombreMetrica Nombre de la métrica
     * @param observaciones Arreglo de valores observados
     * @return IntervaloConfianza al 95%
     */
    public static IntervaloConfianza desdeObservaciones(
            String nombreMetrica, double[] observaciones) {
        return desdeObservaciones(nombreMetrica, observaciones, 0.95);
    }

    // ── Selección de valor crítico ────────────────────────────────────────────

    /**
     * Selecciona el valor crítico apropiado según el nivel de confianza
     * y el tamaño muestral.
     *
     * Para n >= 30 usa aproximación normal (z).
     * Para n < 30 usa aproximación t de Student tabulada.
     *
     * @param nivelConfianza Nivel de confianza
     * @param n              Tamaño muestral
     * @return Valor crítico apropiado
     */
    private double seleccionarValorCritico(double nivelConfianza, int n) {
        if (n >= 30) {
            // Aproximación normal
            if (nivelConfianza >= 0.99) return Z_99;
            if (nivelConfianza >= 0.95) return Z_95;
            return Z_90;
        }

        // Valores t de Student para muestras pequeñas (95% confianza)
        // Tabla simplificada para gl = n-1
        if (n <= 1)  return Z_99;
        int gl = n - 1;
        double[] tStudent = {
            // gl:  1      2      3      4      5
                  12.706, 4.303, 3.182, 2.776, 2.571,
            // gl:  6      7      8      9     10
                   2.447, 2.365, 2.306, 2.262, 2.228,
            // gl: 11     12     13     14     15
                   2.201, 2.179, 2.160, 2.145, 2.131,
            // gl: 16     17     18     19     20
                   2.120, 2.110, 2.101, 2.093, 2.086,
            // gl: 21     22     23     24     25
                   2.080, 2.074, 2.069, 2.064, 2.060,
            // gl: 26     27     28     29
                   2.056, 2.052, 2.048, 2.045
        };

        if (gl <= 29) return tStudent[gl - 1];
        return Z_95; // Para gl >= 30 usar normal
    }

    // ── Consultas ─────────────────────────────────────────────────────────────

    /**
     * Verifica si un valor cae dentro del intervalo de confianza.
     *
     * @param valor Valor a verificar
     * @return true si limiteInferior <= valor <= limiteSuperior
     */
    public boolean contiene(double valor) {
        return valor >= limiteInferior && valor <= limiteSuperior;
    }

    /**
     * Verifica si dos intervalos de confianza se solapan.
     * Si no se solapan, las métricas son estadísticamente diferentes.
     *
     * @param otro Otro intervalo de confianza
     * @return true si los intervalos se solapan
     */
    public boolean seSolapa(IntervaloConfianza otro) {
        return this.limiteInferior <= otro.limiteSuperior
            && otro.limiteInferior <= this.limiteSuperior;
    }

    /**
     * Verifica si este intervalo es estadísticamente mayor que otro.
     * (El límite inferior de este es mayor que el límite superior del otro)
     *
     * @param otro Intervalo de comparación
     * @return true si este es significativamente mayor
     */
    public boolean esMayorQue(IntervaloConfianza otro) {
        return this.limiteInferior > otro.limiteSuperior;
    }

    /**
     * Calcula el coeficiente de variación (CV = sigma/media).
     * Indica la variabilidad relativa de la métrica.
     *
     * @return CV en porcentaje, o 0 si la media es cero
     */
    public double getCoeficienteVariacion() {
        if (media == 0.0) return 0.0;
        return (desviacionEstandar / Math.abs(media)) * 100.0;
    }

    /**
     * Amplitud del intervalo (limiteSuperior - limiteInferior).
     *
     * @return Amplitud del intervalo
     */
    public double getAmplitud() {
        return limiteSuperior - limiteInferior;
    }

    /**
     * Precisión relativa: margenError / |media| * 100.
     * Indica qué tan preciso es el intervalo respecto a la media.
     *
     * @return Precisión relativa en porcentaje
     */
    public double getPrecisionRelativa() {
        if (media == 0.0) return 0.0;
        return (margenError / Math.abs(media)) * 100.0;
    }

    // ── Getters ───────────────────────────────────────────────────────────────

    public String getNombreMetrica()      { return nombreMetrica; }
    public double getMedia()              { return media; }
    public double getDesviacionEstandar() { return desviacionEstandar; }
    public double getErrorEstandar()      { return errorEstandar; }
    public double getMargenError()        { return margenError; }
    public double getLimiteInferior()     { return limiteInferior; }
    public double getLimiteSuperior()     { return limiteSuperior; }
    public double getNivelConfianza()     { return nivelConfianza; }
    public int getN()                     { return n; }
    public double getValorCritico()       { return valorCritico; }

    // ── toString ──────────────────────────────────────────────────────────────

    @Override
    public String toString() {
        return String.format(
            "IC[%s: %.4f ± %.4f (%.0f%%) " +
            "→ [%.4f, %.4f], n=%d, CV=%.1f%%]",
            nombreMetrica, media, margenError,
            nivelConfianza * 100,
            limiteInferior, limiteSuperior,
            n, getCoeficienteVariacion()
        );
    }
}