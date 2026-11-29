public class UninitializedVariable {

    public int simple() {
        int x;
        return x + 1;                // VAR-UNINITIALIZED: x has no value yet
    }

    public int onlyOneBranch(boolean flag) {
        int y;
        if (flag) {
            y = 5;
        }
        return y;                    // VAR-UNINITIALIZED: y not assigned when flag is false
    }

    public int bothBranches(boolean flag) {
        int z;
        if (flag) {
            z = 1;
        } else {
            z = 2;
        }
        return z;                    // OK: assigned on every path
    }
}