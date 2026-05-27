package proyectosimulacion.estocastico;

/**
 * Distribución Normal implementada mediante el método Box-Muller.
 *
 * Fundamento matemático:
 *   Si X ~ N(mu, sigma), su función de densidad es:
 *       f(x) = (1 / (sigma * sqrt(2*pi))) * e^(-(x-mu)^2 / (2*sigma^2))
 *
 * Método Box-Muller:
 *   Dados U1, U2 ~ U(0,1) independientes, se generan dos valores
 *   independientes Z1, Z2 ~ N(0,1) mediante:
 *       Z1 = sqrt(-2 * ln(U1)) * cos(2 * pi * U2)
 *       Z2 = sqrt(-2 * ln(U1)) * sin(2 * pi * U2)
 *
 *   Luego se transforma a N(mu, sigma):
 *       X = mu + sigma * Z
 *
 *   Optimización: Box-Muller genera DOS valores por cada par (U1, U2).
 *   Esta implementación almacena el segundo valor (Z2) para usarlo
 *   en la siguiente llamada, evitando desperdiciar números generados.
 *   A esto se le llama "Box-Muller con valor en caché".
 *
 * Uso en el simulador hospitalario:
 *   - Perturbaciones en horarios de consulta externa:
 *       La llegada real = hora_programada + N(0, 10 minutos)
 *   - Si la desviación supera +10 minutos, la cita se considera perdida
 *   - Modelado de tiempos de atención con variabilidad simétrica
 *
 * Parámetros:
 *   mu    = media (centro de la distribución)
 *   sigma = desviación estándar (sigma > 0)
 */
public class DistribucionNormal {

    // ── Atributos ────────────────────────────────────────────────────────────

    /** Media de la distribución */
    private double mu;

    /** Desviación estándar (sigma > 0) */
    private double sigma;

    /** Generador base de números U(0,1) */
    private GeneradorAleatorio generador;

    /**
     * Valor Z2 almacenado del par Box-Muller anterior.
     * Box-Muller genera dos valores por llamada; el segundo
     * se guarda aquí para devolverse en la siguiente invocación.
     */
    private double valorCacheado;

    /** Indica si hay un valor Z2 disponible en caché */
    private boolean hayValorCacheado;

    /** Contador de muestras generadas */
    private long muestrasGeneradas;

    /** Acumulador para media muestral */
    private double sumaAcumulada;

    /** Acumulador para varianza muestral (método de Welford) */
    private double sumaVarianza;

    // ── Constructores ────────────────────────────────────────────────────────

    /**
     * Constructor principal.
     *
     * @param mu        Media de la distribución
     * @param sigma     Desviación estándar (sigma > 0)
     * @param generador Generador pseudoaleatorio compartido
     */
    public DistribucionNormal(double mu, double sigma,
            GeneradorAleatorio generador) {
        if (sigma <= 0) {
            throw new IllegalArgumentException(
                "Sigma debe ser mayor que cero. Valor recibido: " + sigma
            );
        }
        if (generador == null) {
            throw new IllegalArgumentException(
                "El generador no puede ser nulo."
            );
        }
        this.mu = mu;
        this.sigma = sigma;
        this.generador = generador;
        this.valorCacheado = 0.0;
        this.hayValorCacheado = false;
        this.muestrasGeneradas = 0;
        this.sumaAcumulada = 0.0;
        this.sumaVarianza = 0.0;
    }

    /**
     * Constructor para N(0,1) estándar.
     * Útil cuando se necesita solo el valor Z antes de transformar.
     *
     * @param generador Generador pseudoaleatorio compartido
     */
    public static DistribucionNormal estandar(GeneradorAleatorio generador) {
        return new DistribucionNormal(0.0, 1.0, generador);
    }

    /**
     * Constructor para modelar perturbaciones de citas en consulta externa.
     * Según el enunciado: desviación estándar = 10 minutos, media = 0
     * (la perturbación es respecto a la hora programada).
     *
     * @param generador Generador pseudoaleatorio compartido
     * @return Instancia configurada para perturbaciones de citas
     */
    public static DistribucionNormal paraPerturbacionCitas(
            GeneradorAleatorio generador) {
        return new DistribucionNormal(0.0, 10.0, generador);
    }

    // ── Generación de muestras ───────────────────────────────────────────────

    /**
     * Genera una muestra aleatoria ~ N(mu, sigma) usando Box-Muller.
     *
     * Algoritmo Box-Muller con caché:
     *   1. Si hay valor cacheado de la llamada anterior, devolverlo transformado
     *   2. Si no, generar par (U1, U2) ~ U(0,1)
     *   3. Calcular R = sqrt(-2 * ln(U1))
     *   4. Z1 = R * cos(2*pi*U2)  ← se devuelve ahora
     *      Z2 = R * sin(2*pi*U2)  ← se guarda para la siguiente llamada
     *   5. Transformar Z a N(mu, sigma): X = mu + sigma * Z
     *
     * @return Valor distribuido como N(mu, sigma)
     */
    public double siguienteMuestra() {
        double z;

        if (hayValorCacheado) {
            // Usar el Z2 guardado del par anterior
            z = valorCacheado;
            hayValorCacheado = false;
        } else {
            // Generar nuevo par Box-Muller
            double u1 = generador.siguiente();
            double u2 = generador.siguiente();

            // Protección contra ln(0)
            if (u1 == 0.0) u1 = 1e-10;

            double r = Math.sqrt(-2.0 * Math.log(u1));
            double angulo = 2.0 * Math.PI * u2;

            // Z1: se devuelve ahora
            z = r * Math.cos(angulo);

            // Z2: se guarda para la siguiente llamada
            valorCacheado = r * Math.sin(angulo);
            hayValorCacheado = true;
        }

        // Transformar N(0,1) → N(mu, sigma)
        double muestra = mu + sigma * z;

        // Actualizar estadísticas con método de Welford (numéricamente estable)
        muestrasGeneradas++;
        double delta = muestra - sumaAcumulada / Math.max(1, muestrasGeneradas - 1);
        sumaAcumulada += muestra;
        if (muestrasGeneradas > 1) {
            sumaVarianza += delta * (muestra - sumaAcumulada / muestrasGeneradas);
        }

        return muestra;
    }

    /**
     * Genera una muestra truncada en [minimo, maximo].
     * Si el valor cae fuera del rango, se regenera (aceptación-rechazo simple).
     *
     * Útil para tiempos de atención que no pueden ser negativos
     * o que tienen límites físicos razonables.
     *
     * Advertencia: si el rango es muy estrecho respecto a sigma,
     * este método puede ser lento. En ese caso ajustar mu y sigma.
     *
     * @param minimo Límite inferior del rango aceptado
     * @param maximo Límite superior del rango aceptado
     * @return Muestra en [minimo, maximo]
     */
    public double siguienteMuestaTruncada(double minimo, double maximo) {
        if (minimo >= maximo) {
            throw new IllegalArgumentException(
                "El mínimo debe ser menor que el máximo."
            );
        }
        double muestra;
        int intentos = 0;
        do {
            muestra = siguienteMuestra();
            intentos++;
            if (intentos > 1000) {
                // Fallback: devolver la media si el rango es muy restrictivo
                return Math.max(minimo, Math.min(maximo, mu));
            }
        } while (muestra < minimo || muestra > maximo);
        return muestra;
    }

    /**
     * Genera una muestra truncada en [0, +inf).
     * Garantiza valores no negativos, útil para tiempos de atención.
     *
     * @return Muestra no negativa ~ N(mu, sigma) truncada en 0
     */
    public double siguienteMuestraNonNegativa() {
        double muestra;
        do {
            muestra = siguienteMuestra();
        } while (muestra < 0);
        return muestra;
    }

    /**
     * Genera n muestras y las devuelve en un arreglo.
     *
     * @param n Cantidad de muestras
     * @return Arreglo con n valores N(mu, sigma)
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
     * Genera solo el valor Z ~ N(0,1) sin transformar a (mu, sigma).
     * Útil cuando otras clases necesitan la normal estándar directamente
     * (por ejemplo, DistribucionPoisson para su aproximación normal).
     *
     * @return Valor Z ~ N(0,1)
     */
    public double siguienteZ() {
        double muOriginal = this.mu;
        double sigmaOriginal = this.sigma;
        this.mu = 0.0;
        this.sigma = 1.0;
        double z = siguienteMuestra();
        this.mu = muOriginal;
        this.sigma = sigmaOriginal;
        return z;
    }

    // ── Lógica específica para consulta externa ──────────────────────────────

    /**
     * Calcula la desviación de un paciente respecto a su cita programada.
     * Devuelve un valor en minutos: positivo = retraso, negativo = adelanto.
     *
     * Según el enunciado: desviación ~ N(0, 10 minutos).
     *
     * @return Minutos de desviación respecto a la hora programada
     */
    public double desviacionCita() {
        return siguienteMuestra();
    }

    /**
     * Determina si una cita se considera perdida.
     * Según el enunciado: perdida si el retraso supera 10 minutos.
     *
     * @param umbralRetrasoMinutos Límite de tolerancia en minutos
     * @return true si la cita se considera perdida
     */
    public boolean citaPerdida(double umbralRetrasoMinutos) {
        return desviacionCita() > umbralRetrasoMinutos;
    }

    // ── Funciones de la distribución ─────────────────────────────────────────

    /**
     * Función de densidad de probabilidad (PDF) evaluada en x.
     *   f(x) = (1/(sigma*sqrt(2*pi))) * e^(-(x-mu)^2/(2*sigma^2))
     *
     * @param x Punto de evaluación
     * @return Densidad en x
     */
    public double pdf(double x) {
        double exponente = -0.5 * Math.pow((x - mu) / sigma, 2);
        return (1.0 / (sigma * Math.sqrt(2.0 * Math.PI))) * Math.exp(exponente);
    }

    /**
     * Función de distribución acumulada (CDF) aproximada mediante
     * la función de error (erf).
     *   F(x) = 0.5 * (1 + erf((x - mu) / (sigma * sqrt(2))))
     *
     * Se usa la aproximación de Abramowitz y Stegun para erf,
     * con error máximo < 1.5e-7, suficiente para simulación.
     *
     * @param x Punto de evaluación
     * @return P(X <= x)
     */
    public double cdf(double x) {
        double z = (x - mu) / (sigma * Math.sqrt(2.0));
        return 0.5 * (1.0 + erf(z));
    }

    /**
     * Probabilidad de que la desviación de una cita supere un umbral.
     *   P(X > umbral) = 1 - F(umbral)
     *
     * Ejemplo: P(retraso > 10 min) con N(0, 10)
     *
     * @param umbral Valor de corte
     * @return P(X > umbral)
     */
    public double probabilidadSuperarUmbral(double umbral) {
        return 1.0 - cdf(umbral);
    }

    /**
     * Probabilidad de que X caiga entre a y b.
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

    /**
     * Aproximación de la función de error (erf) mediante polinomio.
     * Algoritmo de Abramowitz y Stegun (fórmula 7.1.26).
     * Error máximo: |epsilon| < 1.5e-7
     *
     * @param x Argumento de erf
     * @return Valor aproximado de erf(x)
     */
    private double erf(double x) {
        // Constantes de Abramowitz y Stegun
        final double T1 = 0.254829592;
        final double T2 = -0.284496736;
        final double T3 = 1.421413741;
        final double T4 = -1.453152027;
        final double T5 = 1.061405429;
        final double P  = 0.3275911;

        int signo = (x >= 0) ? 1 : -1;
        double xAbs = Math.abs(x);

        double t = 1.0 / (1.0 + P * xAbs);
        double y = 1.0 - ((((T5 * t + T4) * t + T3) * t + T2) * t + T1)
                         * t * Math.exp(-xAbs * xAbs);

        return signo * y;
    }

    // ── Propiedades teóricas ─────────────────────────────────────────────────

    /**
     * @return Media teórica mu
     */
    public double getMediaTeorica() {
        return mu;
    }

    /**
     * @return Varianza teórica sigma^2
     */
    public double getVarianzaTeorica() {
        return sigma * sigma;
    }

    /**
     * @return Desviación estándar teórica sigma
     */
    public double getDesviacionTeorica() {
        return sigma;
    }

    // ── Estadísticas muestrales ──────────────────────────────────────────────

    /**
     * @return Media calculada sobre todas las muestras generadas
     */
    public double getMediaMuestral() {
        if (muestrasGeneradas == 0) return 0.0;
        return sumaAcumulada / muestrasGeneradas;
    }

    /**
     * @return Varianza muestral calculada con el método de Welford
     *         (numéricamente estable, un solo paso)
     */
    public double getVarianzaMuestral() {
        if (muestrasGeneradas < 2) return 0.0;
        return sumaVarianza / (muestrasGeneradas - 1);
    }

    /**
     * @return Desviación estándar muestral
     */
    public double getDesviacionMuestral() {
        return Math.sqrt(getVarianzaMuestral());
    }

    /**
     * @return Total de muestras generadas
     */
    public long getMuestrasGeneradas() {
        return muestrasGeneradas;
    }

    /**
     * Reinicia contadores de estadísticas y limpia el caché Box-Muller.
     */
    public void reiniciarEstadisticas() {
        this.muestrasGeneradas = 0;
        this.sumaAcumulada = 0.0;
        this.sumaVarianza = 0.0;
        this.hayValorCacheado = false;
        this.valorCacheado = 0.0;
    }

    // ── Getters y Setters ────────────────────────────────────────────────────

    public double getMu() { return mu; }

    public void setMu(double mu) { this.mu = mu; }

    public double getSigma() { return sigma; }

    public void setSigma(double sigma) {
        if (sigma <= 0) {
            throw new IllegalArgumentException(
                "Sigma debe ser mayor que cero."
            );
        }
        this.sigma = sigma;
        // Limpiar caché al cambiar parámetros
        this.hayValorCacheado = false;
    }

    public GeneradorAleatorio getGenerador() { return generador; }

    // ── toString ─────────────────────────────────────────────────────────────

    @Override
    public String toString() {
        return String.format(
            "DistribucionNormal[mu=%.4f, sigma=%.4f, muestras=%d, " +
            "mediaObs=%.4f, sigmaObs=%.4f, cacheLleno=%b]",
            mu, sigma, muestrasGeneradas,
            getMediaMuestral(), getDesviacionMuestral(), hayValorCacheado
        );
    }
}