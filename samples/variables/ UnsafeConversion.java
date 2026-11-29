public class UnsafeConversion {

    public int round(double price) {
        return (int) price;          // VAR-UNSAFE-CONVERSION: double -> int
    }

    public String name(Object value) {
        return (String) value;       // VAR-UNSAFE-CONVERSION: Object cast, no instanceof
    }

    public String safeName(Object value) {
        if (value instanceof String) {
            return (String) value;   // OK: guarded by instanceof
        }
        return "";
    }

    public long widen(int a) {
        return (long) a;             // OK: widening
    }
}