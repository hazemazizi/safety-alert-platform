package com.safetyalert.users.account;

import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository users;

    UserService(UserRepository users) {
        this.users = users;
    }

    public User get(UUID id) {
        return users.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
    }

    public Page<User> list(int page, int size) {
        return users.findAll(PageRequest.of(page, size, Sort.by("createdAt", "id")));
    }

    @Transactional
    public User updateProfile(UUID id, String fullName, String phone) {
        User user = get(id);
        user.updateProfile(fullName, phone);
        return user;
    }

    @Transactional
    public User changeRole(UUID actingAdminId, UUID targetId, Role role) {
        // Guarantees that at least one administrator always remains.
        if (actingAdminId.equals(targetId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You cannot change your own role");
        }
        User user = get(targetId);
        user.changeRole(role);
        return user;
    }
}
