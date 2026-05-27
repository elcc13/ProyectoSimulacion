package proyectosimulacion.estocastico;

/**
 * Implementación del método de Transformada Inversa para generación
 * de variables aleatorias a partir de distribuciones arbitrarias.
 *
 * Fundamento matemático:
 *   Si U ~ U(0,1) y F(x) es la CDF de una distribución,
 *   entonces X = F^(-1)(U) tiene exactamente la distribución F.
 *
 *   Para distribuciones continuas con inversa analítica conocida
 *   (como la Exponencial), la transformada inversa es exacta y eficiente.
 *
 *   Para distribuciones discretas o sin inversa analítica,
 *   se usa búsqueda en tabla de probabilidades acumuladas.
 *
 * Casos implementados:
 *
 *   1) Transformada inversa continua general:
 *      Recibe una tabla de pares (x, F(x)) y busca el x correspondiente
 *      a un U dado mediante interpolación lineal.
 *
 *   2) Transformada inversa discreta:
 *      Recibe una tabla de probabilidades P(X = xi) y devuelve
 *      el valor xi cuya CDF acumulada supera a U por primera vez.
 *      Útil para modelar estados con probabilidades dadas
 *      (ej: probabilidad de pasar de urgencias a hospitalización).
 *
 *   3) Distribución empírica:
 *      Construye la CDF a partir de datos observados y genera
 *      muestras que replican el comportamiento real.
 *      Útil si se tienen datos históricos del hospital.
 *
 * Relación con el sistema:
 *   Esta clase complementa a las distribuciones analíticas.
 *   Cuando la distribución real no es Exponencial, Normal ni Poisson,
 *   se puede modelar con datos empíricos usando esta clase.
 *   También es usada por CadenaMarkov para seleccionar el siguiente
 *   estado dado un vector de probabilidades de transición.
 */
public class TransformadaInversa {

    // ── Generador base ────────────────────────────────────────────────────────
    private GeneradorAleatorio generador;

    // ── Constructor ───────────────────────────────────────────────────────────

    /**
     * @param generador Generador pseudoaleatorio compartido del sistema
     */
    public TransformadaInversa(GeneradorAleatorio generador) {
        if (generador == null) {
            throw new IllegalArgumentException(
                "El generador no puede ser nulo."
            );
        }
        this.generador = generador;
    }

    // ── Transformada inversa discreta ─────────────────────────────────────────

    /**
     * Selecciona un índice según un vector de probabilidades discretas.
     *
     * Algoritmo:
     *   1. Generar U ~ U(0,1)
     *   2. Acumular probabilidades: F(0), F(1), ..., F(n-1)
     *   3. Devolver el primer índice i tal que F(i) >= U
     *
     * Ejemplo de uso en CadenaMarkov:
     *   double[] probs = {0.3, 0.5, 0.2}; // P(ir a estado 0, 1, 2)
     *   int siguiente = ti.seleccionarIndice(probs);
     *
     * @param probabilidades Vector de probabilidades (deben sumar 1.0)
     * @return Índice seleccionado en [0, probabilidades.length - 1]
     */
    public int seleccionarIndice(double[] probabilidades) {
        validarProbabilidades(probabilidades);
        double u = generador.siguiente();
        double acumulada = 0.0;
        for (int i = 0; i < probabilidades.length; i++) {
            acumulada += probabilidades[i];
            if (u <= acumulada) return i;
        }
        // Por errores de redondeo, devolver el último índice
        return probabilidades.length - 1;
    }

    /**
     * Selecciona un valor de un conjunto discreto según sus probabilidades.
     *
     * Ejemplo:
     *   String[] estados = {"ALTA", "HOSPITALIZACION", "OBSERVACION"};
     *   double[] probs   = {0.6,    0.3,               0.1};
     *   // devuelve uno de los strings según las probabilidades dadas
     *
     * @param valores         Arreglo de valores a seleccionar
     * @param probabilidades  Probabilidad de cada valor (misma longitud)
     * @return El valor seleccionado
     */
    public double seleccionarValor(double[] valores, double[] probabilidades) {
        if (valores.length != probabilidades.length) {
            throw new IllegalArgumentException(
                "Los arreglos de valores y probabilidades deben tener la misma longitud."
            );
        }
        int idx = seleccionarIndice(probabilidades);
        return valores[idx];
    }

    /**
     * Versión con valores enteros.
     *
     * @param valores        Arreglo de enteros a seleccionar
     * @param probabilidades Probabilidad de cada valor
     * @return El entero seleccionado
     */
    public int seleccionarValorEntero(int[] valores, double[] probabilidades) {
        if (valores.length != probabilidades.length) {
            throw new IllegalArgumentException(
                "Los arreglos deben tener la misma longitud."
            );
        }
        int idx = seleccionarIndice(probabilidades);
        return valores[idx];
    }

    // ── Transformada inversa continua por tabla ───────────────────────────────

    /**
     * Genera una muestra a partir de una CDF definida por tabla de puntos,
     * usando interpolación lineal entre los puntos conocidos.
     *
     * La tabla debe estar ordenada de forma creciente en x,
     * con los valores de CDF también crecientes de 0 a 1.
     *
     * Algoritmo:
     *   1. Generar U ~ U(0,1)
     *   2. Buscar el intervalo [cdf[i], cdf[i+1]] que contiene a U
     *   3. Interpolar linealmente para encontrar x:
     *      x = x[i] + (U - cdf[i]) * (x[i+1] - x[i]) / (cdf[i+1] - cdf[i])
     *
     * @param valoresX  Puntos del dominio (arreglo ordenado creciente)
     * @param valoresCDF Valores de la CDF en cada punto (0.0 a 1.0, creciente)
     * @return Muestra generada con interpolación lineal
     */
    public double muestraDesdeTabla(double[] valoresX, double[] valoresCDF) {
        validarTabla(valoresX, valoresCDF);
        double u = generador.siguiente();

        // Caso borde: U menor que el primer punto
        if (u <= valoresCDF[0]) return valoresX[0];

        // Caso borde: U mayor que el último punto
        if (u >= valoresCDF[valoresCDF.length - 1]) {
            return valoresX[valoresX.length - 1];
        }

        // Búsqueda binaria del intervalo que contiene a U
        int izq = 0;
        int der = valoresCDF.length - 1;
        while (der - izq > 1) {
            int mid = (izq + der) / 2;
            if (valoresCDF[mid] <= u) izq = mid;
            else der = mid;
        }

        // Interpolación lineal en el intervalo [izq, der]
        double deltaCDF = valoresCDF[der] - valoresCDF[izq];
        if (deltaCDF == 0.0) return valoresX[izq];

        double t = (u - valoresCDF[izq]) / deltaCDF;
        return valoresX[izq] + t * (valoresX[der] - valoresX[izq]);
    }

    // ── Distribución empírica ─────────────────────────────────────────────────

    /**
     * Construye una CDF empírica a partir de datos observados
     * y genera una muestra a partir de ella.
     *
     * Pasos internos:
     *   1. Ordenar los datos (burbuja, sin Arrays.sort)
     *   2. Construir la CDF: CDF(x_i) = i / n
     *   3. Aplicar transformada inversa por tabla con interpolación
     *
     * Útil cuando se tienen registros históricos del hospital
     * y no se quiere asumir una distribución paramétrica.
     *
     * Nota: para n grande este método es lento por el ordenamiento.
     * Se recomienda preprocesar los datos antes de la simulación.
     *
     * @param datosObservados Arreglo de valores históricos observados
     * @return Muestra que sigue la distribución empírica de los datos
     */
    public double muestraEmpírica(double[] datosObservados) {
        if (datosObservados == null || datosObservados.length == 0) {
            throw new IllegalArgumentException(
                "El arreglo de datos no puede ser nulo o vacío."
            );
        }

        int n = datosObservados.length;

        // Copia para no modificar el arreglo original
        double[] datos = new double[n];
        for (int i = 0; i < n; i++) datos[i] = datosObservados[i];

        // Ordenamiento burbuja (sin Arrays.sort)
        for (int i = 0; i < n - 1; i++) {
            for (int j = 0; j < n - i - 1; j++) {
                if (datos[j] > datos[j + 1]) {
                    double temp = datos[j];
                    datos[j]     = datos[j + 1];
                    datos[j + 1] = temp;
                }
            }
        }

        // Construir CDF empírica: F(x_i) = i / (n-1) para i=0..n-1
        double[] cdfEmpírica = new double[n];
        for (int i = 0; i < n; i++) {
            cdfEmpírica[i] = (double) i / (n - 1);
        }

        return muestraDesdeTabla(datos, cdfEmpírica);
    }

    // ── Distribuciones adicionales por transformada inversa ───────────────────

    /**
     * Genera una muestra de distribución Triangular(min, moda, max)
     * mediante transformada inversa analítica.
     *
     * La distribución triangular es útil para modelar tiempos cuando
     * se conocen el mínimo, el máximo y el valor más probable,
     * pero no se tiene suficiente datos para ajustar otra distribución.
     *
     * CDF:
     *   F(x) = (x-min)^2 / ((max-min)*(moda-min))        si min <= x <= moda
     *   F(x) = 1 - (max-x)^2 / ((max-min)*(max-moda))    si moda < x <= max
     *
     * Inversa:
     *   U < Fc → x = min + sqrt(U*(max-min)*(moda-min))
     *   U >= Fc → x = max - sqrt((1-U)*(max-min)*(max-moda))
     *   donde Fc = (moda-min)/(max-min)
     *
     * @param minimo Valor mínimo posible
     * @param moda   Valor más probable
     * @param maximo Valor máximo posible
     * @return Muestra de la distribución triangular
     */
    public double muestraTriangular(double minimo, double moda, double maximo) {
        if (minimo >= maximo) {
            throw new IllegalArgumentException(
                "El mínimo debe ser menor que el máximo."
            );
        }
        if (moda < minimo || moda > maximo) {
            throw new IllegalArgumentException(
                "La moda debe estar entre el mínimo y el máximo."
            );
        }

        double u  = generador.siguiente();
        double fc = (moda - minimo) / (maximo - minimo);

        if (u < fc) {
            return minimo + Math.sqrt(u * (maximo - minimo) * (moda - minimo));
        } else {
            return maximo - Math.sqrt((1 - u) * (maximo - minimo) * (maximo - moda));
        }
    }

    /**
     * Genera una muestra de distribución Uniforme(a, b)
     * mediante transformada inversa directa.
     *   X = a + (b - a) * U
     *
     * @param a Límite inferior
     * @param b Límite superior
     * @return Muestra en [a, b)
     */
    public double muestraUniforme(double a, double b) {
        if (a >= b) {
            throw new IllegalArgumentException(
                "a debe ser menor que b."
            );
        }
        return a + (b - a) * generador.siguiente();
    }

    /**
     * Genera una muestra de distribución de Erlang(k, lambda).
     * Erlang(k, lambda) es la suma de k variables Exp(lambda) independientes.
     *
     * Útil para modelar tiempos de servicio con múltiples etapas
     * (ej: triage + espera + consulta como proceso en serie).
     *
     * Inversa: X = -(1/lambda) * ln(U1 * U2 * ... * Uk)
     *            = -(1/lambda) * sum(ln(Ui))
     *
     * @param k      Número de etapas (k >= 1)
     * @param lambda Tasa de cada etapa
     * @return Muestra de Erlang(k, lambda)
     */
    public double muestraErlang(int k, double lambda) {
        if (k < 1) {
            throw new IllegalArgumentException("k debe ser >= 1.");
        }
        if (lambda <= 0) {
            throw new IllegalArgumentException("lambda debe ser > 0.");
        }
        double sumaLog = 0.0;
        for (int i = 0; i < k; i++) {
            double u = generador.siguiente();
            if (u == 0.0) u = 1e-10;
            sumaLog += Math.log(u);
        }
        return -sumaLog / lambda;
    }

    // ── Helpers internos ──────────────────────────────────────────────────────

    /**
     * Valida que un vector de probabilidades sea válido:
     * - No nulo ni vacío
     * - Todos los valores >= 0
     * - Suma aproximadamente igual a 1.0 (tolerancia 1e-6)
     */
    private void validarProbabilidades(double[] probabilidades) {
        if (probabilidades == null || probabilidades.length == 0) {
            throw new IllegalArgumentException(
                "El vector de probabilidades no puede ser nulo o vacío."
            );
        }
        double suma = 0.0;
        for (double p : probabilidades) {
            if (p < 0) {
                throw new IllegalArgumentException(
                    "Las probabilidades no pueden ser negativas."
                );
            }
            suma += p;
        }
        if (Math.abs(suma - 1.0) > 1e-6) {
            throw new IllegalArgumentException(
                String.format(
                    "Las probabilidades deben sumar 1.0. Suma actual: %.8f", suma)
            );
        }
    }

    /**
     * Valida una tabla (valoresX, valoresCDF) para transformada inversa:
     * - Misma longitud
     * - Al menos 2 puntos
     * - valoresX creciente
     * - valoresCDF creciente en [0, 1]
     */
    private void validarTabla(double[] valoresX, double[] valoresCDF) {
        if (valoresX == null || valoresCDF == null) {
            throw new IllegalArgumentException("Los arreglos no pueden ser nulos.");
        }
        if (valoresX.length != valoresCDF.length) {
            throw new IllegalArgumentException(
                "Los arreglos deben tener la misma longitud."
            );
        }
        if (valoresX.length < 2) {
            throw new IllegalArgumentException(
                "La tabla debe tener al menos 2 puntos."
            );
        }
        for (int i = 1; i < valoresX.length; i++) {
            if (valoresX[i] <= valoresX[i - 1]) {
                throw new IllegalArgumentException(
                    "valoresX debe ser estrictamente creciente."
                );
            }
            if (valoresCDF[i] < valoresCDF[i - 1]) {
                throw new IllegalArgumentException(
                    "valoresCDF debe ser no decreciente."
                );
            }
        }
    }

    // ── Getter ────────────────────────────────────────────────────────────────

    public GeneradorAleatorio getGenerador() {
        return generador;
    }

    @Override
    public String toString() {
        return String.format(
            "TransformadaInversa[generador=%s]", generador.toString()
        );
    }
}