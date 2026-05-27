package proyectosimulacion.metricas;

/**
 * Calcula estadísticas descriptivas e inferenciales sobre las
 * métricas recolectadas durante la simulación.
 *
 * Implementa sin librerías externas:
 *   - Media, varianza y desviación estándar muestral
 *   - Intervalos de confianza al 90%, 95% y 99%
 *   - Detección del período de calentamiento (warm-up)
 *   - Comparación estadística entre múltiples corridas
 *   - Percentiles mediante ordenamiento sin Arrays.sort
 *
 * Período de calentamiento:
 *   Al inicio de una simulación el sistema está vacío (sin pacientes).
 *   Este estado inicial no representa el comportamiento estacionario
 *   real del hospital. El período de calentamiento es el tiempo que
 *   tarda el sistema en alcanzar el estado estacionario.
 *   Las observaciones durante este período deben excluirse del análisis.
 *   Se detecta mediante el método de Welch: se calcula la media móvil
 *   acumulada y se busca el punto donde se estabiliza.
 */
public class AnalizadorEstadistico {

    // ── Constantes ────────────────────────────────────────────────────────────

    /** Nivel de confianza por defecto */
    private static final double NIVEL_CONFIANZA_DEFAULT = 0.95;

    /** Ventana para el método de Welch (detección de warm-up) */
    private static final int VENTANA_WELCH = 5;

    // ── Atributos ─────────────────────────────────────────────────────────────

    /** Nivel de confianza configurado */
    private double nivelConfianza;

    // ── Constructor ───────────────────────────────────────────────────────────

    /**
     * Constructor con nivel de confianza por defecto (95%).
     */
    public AnalizadorEstadistico() {
        this.nivelConfianza = NIVEL_CONFIANZA_DEFAULT;
    }

    /**
     * Constructor con nivel de confianza personalizado.
     *
     * @param nivelConfianza Nivel de confianza (0.90, 0.95 o 0.99)
     */
    public AnalizadorEstadistico(double nivelConfianza) {
        if (nivelConfianza <= 0 || nivelConfianza >= 1) {
            throw new IllegalArgumentException(
                "El nivel de confianza debe estar en (0, 1)."
            );
        }
        this.nivelConfianza = nivelConfianza;
    }

    // ── Estadísticas descriptivas ─────────────────────────────────────────────

    /**
     * Calcula la media aritmética de un arreglo de observaciones.
     *
     * @param datos Arreglo de observaciones
     * @return Media aritmética, 0 si el arreglo está vacío
     */
    public double calcularMedia(double[] datos) {
        if (datos == null || datos.length == 0) return 0.0;
        double suma = 0.0;
        for (double v : datos) suma += v;
        return suma / datos.length;
    }

    /**
     * Calcula la varianza muestral usando el algoritmo de Welford
     * para estabilidad numérica.
     *
     *   s² = Σ(xi - x̄)² / (n - 1)
     *
     * @param datos Arreglo de observaciones
     * @return Varianza muestral, 0 si n < 2
     */
    public double calcularVarianza(double[] datos) {
        if (datos == null || datos.length < 2) return 0.0;
        double media = calcularMedia(datos);
        double sumaC = 0.0;
        for (double v : datos) {
            double diff = v - media;
            sumaC += diff * diff;
        }
        return sumaC / (datos.length - 1);
    }

    /**
     * Calcula la desviación estándar muestral.
     *
     * @param datos Arreglo de observaciones
     * @return Desviación estándar muestral
     */
    public double calcularDesviacion(double[] datos) {
        return Math.sqrt(calcularVarianza(datos));
    }

    /**
     * Calcula el error estándar de la media: s / sqrt(n).
     *
     * @param datos Arreglo de observaciones
     * @return Error estándar
     */
    public double calcularErrorEstandar(double[] datos) {
        if (datos == null || datos.length == 0) return 0.0;
        return calcularDesviacion(datos) / Math.sqrt(datos.length);
    }

    /**
     * Calcula el mínimo de un arreglo.
     *
     * @param datos Arreglo de observaciones
     * @return Valor mínimo
     */
    public double calcularMinimo(double[] datos) {
        if (datos == null || datos.length == 0) return 0.0;
        double min = datos[0];
        for (double v : datos) if (v < min) min = v;
        return min;
    }

    /**
     * Calcula el máximo de un arreglo.
     *
     * @param datos Arreglo de observaciones
     * @return Valor máximo
     */
    public double calcularMaximo(double[] datos) {
        if (datos == null || datos.length == 0) return 0.0;
        double max = datos[0];
        for (double v : datos) if (v > max) max = v;
        return max;
    }

    /**
     * Calcula un percentil mediante ordenamiento burbuja.
     * No modifica el arreglo original (trabaja sobre una copia).
     *
     * @param datos      Arreglo de observaciones
     * @param percentil  Percentil deseado en [0, 100]
     * @return Valor del percentil
     */
    public double calcularPercentil(double[] datos, double percentil) {
        if (datos == null || datos.length == 0) return 0.0;
        if (percentil < 0 || percentil > 100) {
            throw new IllegalArgumentException(
                "El percentil debe estar en [0, 100]."
            );
        }

        // Copia para no modificar el original
        double[] copia = new double[datos.length];
        for (int i = 0; i < datos.length; i++) copia[i] = datos[i];

        // Ordenamiento burbuja (sin Arrays.sort)
        for (int i = 0; i < copia.length - 1; i++) {
            for (int j = 0; j < copia.length - i - 1; j++) {
                if (copia[j] > copia[j + 1]) {
                    double temp = copia[j];
                    copia[j]     = copia[j + 1];
                    copia[j + 1] = temp;
                }
            }
        }

        // Interpolación lineal para el percentil
        double idx = (percentil / 100.0) * (copia.length - 1);
        int inferior = (int) Math.floor(idx);
        int superior = (int) Math.ceil(idx);

        if (inferior == superior) return copia[inferior];
        double fraccion = idx - inferior;
        return copia[inferior] + fraccion * (copia[superior] - copia[inferior]);
    }

    /**
     * Calcula la mediana (percentil 50).
     *
     * @param datos Arreglo de observaciones
     * @return Mediana
     */
    public double calcularMediana(double[] datos) {
        return calcularPercentil(datos, 50.0);
    }

    // ── Intervalos de confianza ───────────────────────────────────────────────

    /**
     * Calcula el intervalo de confianza para la media de los datos.
     *
     * @param nombreMetrica Nombre descriptivo de la métrica
     * @param datos         Arreglo de observaciones
     * @return IntervaloConfianza calculado
     */
    public IntervaloConfianza calcularIntervalo(String nombreMetrica,
            double[] datos) {
        if (datos == null || datos.length == 0) {
            return new IntervaloConfianza(nombreMetrica, 0, 0, 0,
                    nivelConfianza);
        }
        double media     = calcularMedia(datos);
        double desviacion = calcularDesviacion(datos);
        return new IntervaloConfianza(nombreMetrica, media,
                desviacion, datos.length, nivelConfianza);
    }

    /**
     * Calcula intervalos de confianza para múltiples métricas.
     * Cada fila de la matriz corresponde a una métrica,
     * cada columna a una corrida.
     *
     * @param nombresMetricas Nombres de las métricas
     * @param datos           Matriz [métrica][corrida]
     * @return Arreglo de IntervaloConfianza, uno por métrica
     */
    public IntervaloConfianza[] calcularIntervalos(
            String[] nombresMetricas, double[][] datos) {

        if (nombresMetricas == null || datos == null) return null;
        int n = Math.min(nombresMetricas.length, datos.length);
        IntervaloConfianza[] intervalos = new IntervaloConfianza[n];

        for (int i = 0; i < n; i++) {
            intervalos[i] = calcularIntervalo(nombresMetricas[i], datos[i]);
        }
        return intervalos;
    }

    // ── Detección de período de calentamiento ─────────────────────────────────

    /**
     * Detecta el período de calentamiento (warm-up) usando el método de Welch.
     *
     * Algoritmo de Welch:
     *   1. Calcular la media móvil acumulada Y(i) para cada observación i
     *   2. Calcular la media móvil suavizada con ventana w:
     *         Ȳ(i) = promedio de Y(i-w) a Y(i+w)
     *   3. El warm-up termina donde Ȳ(i) se estabiliza (variación < umbral)
     *
     * @param datos   Serie temporal de observaciones
     * @param umbral  Variación relativa máxima para considerar estabilidad
     * @return Índice donde termina el período de calentamiento
     */
    public int detectarWarmUp(double[] datos, double umbral) {
        if (datos == null || datos.length < 2 * VENTANA_WELCH + 1) return 0;

        int n = datos.length;

        // Calcular medias móviles acumuladas
        double[] mediaAcumulada = new double[n];
        double suma = 0.0;
        for (int i = 0; i < n; i++) {
            suma += datos[i];
            mediaAcumulada[i] = suma / (i + 1);
        }

        // Suavizar con ventana de Welch
        double[] suavizada = new double[n];
        for (int i = VENTANA_WELCH; i < n - VENTANA_WELCH; i++) {
            double s = 0.0;
            for (int j = i - VENTANA_WELCH; j <= i + VENTANA_WELCH; j++) {
                s += mediaAcumulada[j];
            }
            suavizada[i] = s / (2 * VENTANA_WELCH + 1);
        }

        // Buscar punto de estabilización
        for (int i = VENTANA_WELCH + 1; i < n - VENTANA_WELCH; i++) {
            if (suavizada[i] == 0.0) continue;
            double variacion = Math.abs(suavizada[i] - suavizada[i - 1])
                / Math.abs(suavizada[i]);
            if (variacion < umbral) return i;
        }

        // Si no se detecta, usar 10% de los datos como warm-up
        return n / 10;
    }

    /**
     * Detecta el warm-up con umbral por defecto del 5%.
     *
     * @param datos Serie temporal de observaciones
     * @return Índice donde termina el período de calentamiento
     */
    public int detectarWarmUp(double[] datos) {
        return detectarWarmUp(datos, 0.05);
    }

    /**
     * Elimina el período de calentamiento de los datos y retorna
     * solo las observaciones del estado estacionario.
     *
     * @param datos     Serie temporal completa
     * @param indiceWarmUp Índice donde termina el warm-up
     * @return Subarreglo desde indiceWarmUp hasta el final
     */
    public double[] eliminarWarmUp(double[] datos, int indiceWarmUp) {
        if (datos == null || indiceWarmUp >= datos.length) return new double[0];
        int n = datos.length - indiceWarmUp;
        double[] estacionario = new double[n];
        for (int i = 0; i < n; i++) {
            estacionario[i] = datos[indiceWarmUp + i];
        }
        return estacionario;
    }

    // ── Comparación entre corridas ────────────────────────────────────────────

    /**
     * Compara dos conjuntos de observaciones y determina si son
     * estadísticamente diferentes al nivel de confianza configurado.
     *
     * Usa el método de diferencias: d_i = x_i - y_i
     * Si el intervalo de confianza de las diferencias no contiene 0,
     * las medias son estadísticamente diferentes.
     *
     * @param datosA Observaciones del escenario A
     * @param datosB Observaciones del escenario B
     * @return true si las medias son estadísticamente diferentes
     */
    public boolean sonEstadisticamenteDiferentes(double[] datosA,
            double[] datosB) {
        if (datosA == null || datosB == null) return false;
        int n = Math.min(datosA.length, datosB.length);
        if (n == 0) return false;

        double[] diferencias = new double[n];
        for (int i = 0; i < n; i++) {
            diferencias[i] = datosA[i] - datosB[i];
        }

        IntervaloConfianza ic = calcularIntervalo("diferencias", diferencias);
        return !ic.contiene(0.0);
    }

    /**
     * Calcula el número mínimo de corridas necesarias para obtener
     * una precisión relativa deseada en la estimación de la media.
     *
     * Fórmula: n = (z * s / (epsilon * x̄))²
     *   Donde epsilon es la precisión relativa deseada (ej: 0.05 para 5%)
     *
     * @param datos            Muestra piloto de observaciones
     * @param precisionDeseada Precisión relativa deseada en (0, 1)
     * @return Número mínimo de corridas recomendado
     */
    public int calcularCorridasNecesarias(double[] datos,
            double precisionDeseada) {
        if (datos == null || datos.length == 0) return 30;

        double media     = calcularMedia(datos);
        double desviacion = calcularDesviacion(datos);

        if (media == 0.0) return 30;

        double z = IntervaloConfianza.Z_95;
        double ratio = (z * desviacion) / (precisionDeseada * Math.abs(media));
        return (int) Math.ceil(ratio * ratio);
    }

    // ── Resumen estadístico ───────────────────────────────────────────────────

    /**
     * Genera un resumen estadístico completo de un arreglo de datos.
     *
     * @param nombreMetrica Nombre de la métrica
     * @param datos         Arreglo de observaciones
     * @return String con el resumen completo
     */
    public String generarResumen(String nombreMetrica, double[] datos) {
        if (datos == null || datos.length == 0) {
            return String.format("%-30s : sin datos\n", nombreMetrica);
        }

        IntervaloConfianza ic = calcularIntervalo(nombreMetrica, datos);

        return String.format(
            "%-30s : media=%-10.4f  sigma=%-10.4f  " +
            "min=%-10.4f  max=%-10.4f  " +
            "IC95=[%-10.4f, %-10.4f]  n=%d\n",
            nombreMetrica,
            calcularMedia(datos),
            calcularDesviacion(datos),
            calcularMinimo(datos),
            calcularMaximo(datos),
            ic.getLimiteInferior(),
            ic.getLimiteSuperior(),
            datos.length
        );
    }

    // ── Getter / Setter ───────────────────────────────────────────────────────

    public double getNivelConfianza() { return nivelConfianza; }

    public void setNivelConfianza(double nivelConfianza) {
        if (nivelConfianza <= 0 || nivelConfianza >= 1) {
            throw new IllegalArgumentException(
                "El nivel de confianza debe estar en (0, 1)."
            );
        }
        this.nivelConfianza = nivelConfianza;
    }

    @Override
    public String toString() {
        return String.format(
            "AnalizadorEstadistico[nivelConfianza=%.0f%%]",
            nivelConfianza * 100
        );
    }
}