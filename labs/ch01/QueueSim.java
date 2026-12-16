import java.util.Random;

/** صف یک پیوند خروجی: ورود پواسون، زمان ارسال ثابت (M/D/1) یا نمایی (M/M/1).
 *  زمان‌ها بر حسب S، زمان ارسال یک بستهٔ میانگین، است.  java QueueSim.java */
public class QueueSim {
    static final int PACKETS = 1_000_000, WARMUP = 50_000, RUNS = 10;
    static final double T95 = 2.262;    // ضریب استیودنت برای ۱۰ اجرا و بازهٔ ۹۵ درصد

    public static void main(String[] args) {
        System.out.println(" rho |  M/D/1 sim        theory |  M/M/1 sim        theory");
        for (double rho : new double[] {0.3, 0.5, 0.7, 0.8, 0.9}) {
            double mm1 = rho / (1 - rho);
            System.out.printf("%.2f | %s  %6.3f | %s  %6.3f%n",
                    rho, estimate(rho, false), mm1 / 2, estimate(rho, true), mm1);
        }
    }

    static String estimate(double rho, boolean exponential) {
        double sum = 0, squares = 0;
        for (int run = 0; run < RUNS; run++) {
            double w = meanWait(rho, exponential, new Random(1000 + run));
            sum += w;
            squares += w * w;
        }
        double mean = sum / RUNS;
        double sd = Math.sqrt((squares - RUNS * mean * mean) / (RUNS - 1));
        return String.format("%6.3f ± %.3f", mean, T95 * sd / Math.sqrt(RUNS));
    }

    /** رابطهٔ لیندلی: انتظار بستهٔ بعدی = max(0, انتظار این بسته + زمان ارسالش − فاصلهٔ دو ورود) */
    static double meanWait(double rho, boolean exponential, Random rnd) {
        double wait = 0, total = 0;
        for (int i = 0; i < WARMUP + PACKETS; i++) {
            if (i >= WARMUP) total += wait;
            double service = exponential ? rnd.nextExponential() : 1;
            wait = Math.max(0, wait + service - rnd.nextExponential() / rho);
        }
        return total / PACKETS;
    }
}
