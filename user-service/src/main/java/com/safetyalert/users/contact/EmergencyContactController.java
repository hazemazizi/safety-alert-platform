package com.safetyalert.users.contact;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/users/me/contacts")
class EmergencyContactController {

    record ContactRequest(
            @NotBlank @Size(max = 100) String name,
            @NotBlank @Pattern(regexp = "\\+?[0-9 ]{6,19}", message = "must be a valid phone number") String phone,
            @Size(max = 50) String relationship) {
    }

    record ContactResponse(UUID id, String name, String phone, String relationship) {

        static ContactResponse from(EmergencyContact contact) {
            return new ContactResponse(contact.getId(), contact.getName(), contact.getPhone(),
                    contact.getRelationship());
        }
    }

    private final EmergencyContactRepository contacts;

    EmergencyContactController(EmergencyContactRepository contacts) {
        this.contacts = contacts;
    }

    @GetMapping
    List<ContactResponse> list(@AuthenticationPrincipal Jwt jwt) {
        return contacts.findByUserIdOrderByName(UUID.fromString(jwt.getSubject())).stream()
                .map(ContactResponse::from)
                .toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ContactResponse add(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ContactRequest request) {
        return ContactResponse.from(contacts.save(new EmergencyContact(
                UUID.fromString(jwt.getSubject()), request.name(), request.phone(), request.relationship())));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        // Scoped to the caller, so another user's contact looks the same as a missing one.
        if (contacts.deleteByIdAndUserId(id, UUID.fromString(jwt.getSubject())) == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Contact not found");
        }
    }
}
