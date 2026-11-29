public class UnusedVariable {

    public void run(int a) {
        int result = a * 2;          // VAR-UNUSED: gets a value, never read
        int counter = 0;
        counter++;                   // VAR-UNUSED: only incremented, never read
        int used = a + 1;
        System.out.println(used);    // OK: read
    }
}