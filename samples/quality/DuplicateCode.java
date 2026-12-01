/**
 * Demonstrates QUA-DUPLICATE-CODE: methodA and methodB contain the same 5 statements.
 */
public class DuplicateCode {

    /**
     * Original block.
     */
    public void methodA() {
        int total = 0;
        int count = 0;
        total += count;
        System.out.println(total);
        count++;
    }

    /**
     * Copy of the block in methodA.
     */
    public void methodB() {
        int total = 0;
        int count = 0;
        total += count;
        System.out.println(total);
        count++;
    }
}