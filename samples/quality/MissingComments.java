public class MissingComments {

    public void createUser() {
        System.out.println("user created");
    }

    public int countUsers() {
        return 0;
    }

    // An ordinary comment is not Javadoc, so this method is still reported.
    public void deleteUser() {
        System.out.println("user deleted");
    }

    private void helper() {
        System.out.println("private methods do not need Javadoc");
    }
}