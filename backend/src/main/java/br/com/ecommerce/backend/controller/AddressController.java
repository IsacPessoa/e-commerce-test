package br.com.ecommerce.backend.controller;

import br.com.ecommerce.backend.dto.AddressRequest;
import br.com.ecommerce.backend.dto.AddressResponse;
import br.com.ecommerce.backend.entity.Address;
import br.com.ecommerce.backend.entity.User;
import br.com.ecommerce.backend.service.AddressService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/addresses")
@RequiredArgsConstructor
public class AddressController {

    private final AddressService addressService;

    @GetMapping
    public List<AddressResponse> list(@AuthenticationPrincipal User user) {
        return addressService.list(user).stream().map(this::toResponse).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AddressResponse create(@AuthenticationPrincipal User user,
                                  @Valid @RequestBody AddressRequest request) {
        return toResponse(addressService.create(user, request));
    }

    @PutMapping("/{id}")
    public AddressResponse update(@AuthenticationPrincipal User user,
                                  @PathVariable Long id,
                                  @Valid @RequestBody AddressRequest request) {
        return toResponse(addressService.update(user, id, request));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal User user, @PathVariable Long id) {
        addressService.delete(user, id);
    }

    private AddressResponse toResponse(Address a) {
        return new AddressResponse(a.getId(), a.getLabel(), a.getRecipient(), a.getCep(), a.getStreet(),
                a.getNumber(), a.getComplement(), a.getNeighborhood(), a.getCity(), a.getState());
    }
}
