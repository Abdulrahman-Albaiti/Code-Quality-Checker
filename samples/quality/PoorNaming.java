/**
 * Demonstrates QUA-POOR-NAMING: bad class, method, field and variable names.
 */
class studentManager {

    int StudentAge;

    void CalculateTotal() {
        int x = 10;
        int Total_Count = x * 2;
        System.out.println(Total_Count);
    }

    void validNames() {
        for (int i = 0; i < 3; i++) {
            System.out.println(i);
        }
    }
}