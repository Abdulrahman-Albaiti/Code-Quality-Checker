/**
 * Demonstrates QUA-TOO-MANY-PARAMETERS: registerUser() takes 5 parameters (limit is 4).
 */
public class TooManyParameters {

    /**
     * Registers a user.
     *
     * @param name    the user name
     * @param email   the e-mail address
     * @param age     the age in years
     * @param address the postal address
     * @param phone   the phone number
     */
    public void registerUser(String name, String email, int age, String address, String phone) {
        System.out.println(name + " " + email + " " + age + " " + address + " " + phone);
    }
}