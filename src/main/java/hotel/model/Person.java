package hotel.model;

import hotel.util.Validator;

/**
 * Shared base class for every person stored by the application.
 */
public abstract class Person {

    private int id;
    private String name;
    private String phone;
    private String email;

    /**
     * Creates a person.
     *
     * @param id    database identifier, or {@code 0} for a new record
     * @param name  full name
     * @param phone contact phone number
     * @param email contact e-mail address
     */
    protected Person(int id, String name, String phone, String email) {
        setId(id);
        setName(name);
        setPhone(phone);
        setEmail(email);
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        Validator.requireNonNegative(id, "Id");
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = Validator.requireNonBlank(name, "Name");
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = Validator.requireValidPhone(phone, "Phone");
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = Validator.requireValidEmail(email, "E-mail");
    }

    @Override
    public String toString() {
        return String.format("Person{id=%d, name='%s', phone='%s', email='%s'}",
                id, name, phone, email);
    }
}
