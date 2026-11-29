public class IncorrectType {

    public void run() {
        int number = "abc";          // VAR-INCORRECT-TYPE: String into int
        String text = 42;            // VAR-INCORRECT-TYPE: int into String
        boolean flag = 1;            // VAR-INCORRECT-TYPE: int into boolean
        int whole = 3.14;            // VAR-INCORRECT-TYPE: double into int (lossy)
        byte small = 10;             // OK: constant fits in a byte
        double fine = 5;             // OK: int widens to double
        System.out.println(number + text + flag + whole + small + fine);
    }
}