public class NeverUsedVariable {

    public void run() {
        int forgotten;               // VAR-NEVER-USED: declared, never mentioned again
        String name = "ccq";
        System.out.println(name);    // OK
    }
}