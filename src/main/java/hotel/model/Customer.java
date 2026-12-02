package hotel.model;

import hotel.util.Validator;

/**
 * A hotel guest.
 */
public class Customer extends Person {

    private String nationalId;
    private String address;

    /**
     * Creates a customer.
     *
     * @param id         database identifier, or {@code 0} for a new record
     * @param name       full name
     * @param phone      contact phone number
     * @param email      contact e-mail address
     * @param nationalId unique national identifier
     * @param address    optional address
     */
    public Customer(int id, String name, String phone, String email,
                    String nationalId, String address) {
        super(id, name, phone, email);
        setNationalId(nationalId);
        setAddress(address);
    }

    public String getNationalId() {
        return nationalId;
    }

    public void setNationalId(String nationalId) {
        this.nationalId = Validator.requireValidNationalId(nationalId, "National ID");
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address == null || address.isBlank() ? null : address.trim();
    }

    @Override
    public String toString() {
        return String.format("Customer{id=%d, name='%s', phone='%s', email='%s', "
                        + "nationalId='%s', address='%s'}",
                getId(), getName(), getPhone(), getEmail(), nationalId, address);
    }
}
