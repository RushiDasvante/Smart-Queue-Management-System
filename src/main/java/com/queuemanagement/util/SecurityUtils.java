package com.queuemanagement.util;

import com.queuemanagement.entity.User;
import com.queuemanagement.exception.UnauthorizedActionException;
import com.queuemanagement.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class SecurityUtils {

    private final UserRepository userRepository;

    /**
     * Returns the full User entity for whoever is making the current request.
     * Throws UnauthorizedActionException if the context is missing or the
     * email no longer exists in the DB (e.g. deleted account).
     */
    public User getCurrentUser() {
        Authentication auth = SecurityContextHolder.getContext()
                                                   .getAuthentication();

        if (auth == null || !auth.isAuthenticated()) {
            throw new UnauthorizedActionException(
                    "No authenticated user found in security context");
        }

        String email = auth.getName(); // getName() returns the principal (email)

        return userRepository.findByEmail(email)
                .orElseThrow(() -> new UnauthorizedActionException(
                        "Authenticated user not found in database: " + email));
    }

    /**
     * Returns the current user's id without loading the full entity.
     * Use this for ownership checks where you only need the id.
     */
    public Long getCurrentUserId() {
        return getCurrentUser().getId();
    }
}