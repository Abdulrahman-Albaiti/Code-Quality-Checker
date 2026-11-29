public class MixedErrors {

    public int calculate(int a, int b, int c, int d, int e) { // Too many parameters
        int unused = 10;                                       // Unused variable
        int x;                                                 // Poor naming
        if (a > 5) {
        }                                                      // Empty branch
        return a / 0;                                          // Division by zero
    }

    public int check(int value) {
        if (value > 0) {
            if (value > 10) {
                if (value > 100) {
                    if (value > 1000) {                        // Deep nesting
                        return 4;
                    }
                }
            }
        }
        return 0;
        System.out.println("never");                           // Dead code
    }

    public void loop() {
        while (true) {                                         // Infinite loop
            System.out.println("running");
        }
    }

    public boolean compare(String s1, String s2) {
        return s1 == s2;                                       // Incorrect condition
    }

    public int convert(double price) {
        return (int) price;                                    // Unsafe conversion
    }

    public void countDown(int n) {
        for (int i = 0; i < n; i--) {                          // Incorrect loop
            System.out.println(i);
        }
    }
}