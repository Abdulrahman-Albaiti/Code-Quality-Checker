/**
 * Demonstrates QUA-LONG-METHOD: processData() is longer than 30 lines.
 */
public class LongMethod {

    /**
     * Prints a lot of values one by one (intentionally too long).
     */
    public void processData() {
        int first = 1;
        int second = 2;
        int third = 3;
        int fourth = 4;
        int fifth = 5;
        int sixth = 6;
        int seventh = 7;
        int eighth = 8;
        int ninth = 9;
        int tenth = 10;
        System.out.println("first " + first);
        System.out.println("second " + second);
        System.out.println("third " + third);
        System.out.println("fourth " + fourth);
        System.out.println("fifth " + fifth);
        System.out.println("sixth " + sixth);
        System.out.println("seventh " + seventh);
        System.out.println("eighth " + eighth);
        System.out.println("ninth " + ninth);
        System.out.println("tenth " + tenth);
        int sum = first + second + third + fourth + fifth;
        int rest = sixth + seventh + eighth + ninth + tenth;
        System.out.println("sum of first five " + sum);
        System.out.println("sum of last five " + rest);
        System.out.println("total " + (sum + rest));
        System.out.println("average " + (sum + rest) / 10);
        System.out.println("minimum " + Math.min(first, tenth));
        System.out.println("maximum " + Math.max(first, tenth));
        System.out.println("difference " + (tenth - first));
        System.out.println("product of first two " + (first * second));
        System.out.println("done");
    }
}