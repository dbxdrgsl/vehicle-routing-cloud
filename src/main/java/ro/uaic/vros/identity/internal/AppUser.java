package ro.uaic.vros.identity.internal;

import jakarta.persistence.*;

@Entity
@Table(name = "app_users")
public class AppUser {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, unique = true, length = 120)
    private String username;
    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Role role;
    @Column(name = "customer_id", unique = true)
    private Long customerId;
    @Column(name = "driver_id", unique = true)
    private Long driverId;

    protected AppUser() {}
    public AppUser(String username, String passwordHash, Role role, Long customerId, Long driverId) {
        this.username = username;
        this.passwordHash = passwordHash;
        this.role = role;
        this.customerId = customerId;
        this.driverId = driverId;
    }
    public Long getId() { return id; }
    public String getUsername() { return username; }
    public String getPasswordHash() { return passwordHash; }
    public Role getRole() { return role; }
    public Long getCustomerId() { return customerId; }
    public Long getDriverId() { return driverId; }
}
