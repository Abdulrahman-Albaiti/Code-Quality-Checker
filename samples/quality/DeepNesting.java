/**
 * Demonstrates QUA-DEEP-NESTING: four nested levels (if, for, while, if); the limit is 3.
 */
public class DeepNesting {

    /**
     * Prints a message from inside four nested blocks.
     *
     * @param ready  whether processing may start
     * @param active whether the inner loop should continue
     * @param urgent whether the message is urgent
     */
    public void process(boolean ready, boolean active, boolean urgent) {
        if (ready) {
            for (int i = 0; i < 10; i++) {
                while (active) {
                    if (urgent) {
                        System.out.println("Deep nesting");
                    }
                    active = false;
                }
            }
        }
    }
}