public class UnmatchedBrace {
    public void run() {
        if (true) {
            System.out.println("{ this brace is inside a string and is ignored");
            // missing closing brace for the if
        }
    }