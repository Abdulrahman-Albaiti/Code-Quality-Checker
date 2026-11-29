public class UndefinedVariable {

    private int total = 0;

    public int sum(int a, int b) {
        int result = a + b;
        total = total + result;      // OK: field and local
        return reslt + missing;      // VAR-UNDEFINED: 'reslt' (typo) and 'missing'
    }
}