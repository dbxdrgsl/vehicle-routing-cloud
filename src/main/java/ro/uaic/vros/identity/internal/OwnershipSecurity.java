package ro.uaic.vros.identity.internal;

import org.springframework.stereotype.Component;
import ro.uaic.vros.identity.internal.AppUserRepository;

@Component("ownershipSecurity")
public class OwnershipSecurity {
    private final AppUserRepository users;
    public OwnershipSecurity(AppUserRepository users) { this.users = users; }
    public boolean ownsCustomer(String username, Long customerId) {
        if (username == null || customerId == null) return false;
        return users.findByUsername(username)
                .map(u -> customerId.equals(u.getCustomerId()))
                .orElse(false);
    }
}
