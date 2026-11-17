package br.com.ecommerce.backend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Who is buying when there is no account: where to send the order e-mails. */
public record GuestContact(
        @NotBlank @Size(max = 255) String name,
        @NotBlank @Email @Size(max = 255) String email
) {

    /** Pasted values often carry spaces; trim before validation so they do not turn into a confusing 400. */
    public GuestContact {
        name = name == null ? null : name.trim();
        email = email == null ? null : email.trim();
    }
}
