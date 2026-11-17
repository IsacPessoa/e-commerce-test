package br.com.ecommerce.backend.service;

import br.com.ecommerce.backend.dto.AddressRequest;
import br.com.ecommerce.backend.entity.Address;
import br.com.ecommerce.backend.entity.ShippingAddress;
import br.com.ecommerce.backend.entity.User;
import br.com.ecommerce.backend.exception.ResourceNotFoundException;
import br.com.ecommerce.backend.repository.AddressRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AddressService {

    private final AddressRepository addressRepository;

    @Transactional(readOnly = true)
    public List<Address> list(User user) {
        return addressRepository.findByUserIdOrderByCreatedAtDesc(user.getId());
    }

    @Transactional
    public Address create(User user, AddressRequest request) {
        Address address = new Address();
        address.setUser(user);
        address.setCreatedAt(LocalDateTime.now());
        apply(address, request);
        return addressRepository.save(address);
    }

    @Transactional
    public Address update(User user, Long id, AddressRequest request) {
        Address address = findOwned(user, id);
        apply(address, request);
        return addressRepository.save(address);
    }

    @Transactional
    public void delete(User user, Long id) {
        addressRepository.delete(findOwned(user, id));
    }

    @Transactional(readOnly = true)
    public Address findOwned(User user, Long id) {
        return addressRepository.findByIdAndUserId(id, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Address not found with id: " + id));
    }

    /** Delivery data frozen into an order, from a saved address... */
    public static ShippingAddress snapshotOf(Address a) {
        return new ShippingAddress(a.getRecipient(), a.getCep(), a.getStreet(), a.getNumber(),
                a.getComplement(), a.getNeighborhood(), a.getCity(), a.getState());
    }

    /** ...or from an address typed at a guest checkout (same normalization as a saved address). */
    public static ShippingAddress snapshotOf(AddressRequest r) {
        return new ShippingAddress(r.recipient().trim(), r.cep().replace("-", ""), r.street().trim(),
                r.number().trim(), r.complement(), r.neighborhood().trim(), r.city().trim(),
                r.state().toUpperCase());
    }

    private void apply(Address address, AddressRequest request) {
        address.setLabel(request.label());
        address.setRecipient(request.recipient().trim());
        address.setCep(request.cep().replace("-", ""));
        address.setStreet(request.street().trim());
        address.setNumber(request.number().trim());
        address.setComplement(request.complement());
        address.setNeighborhood(request.neighborhood().trim());
        address.setCity(request.city().trim());
        address.setState(request.state().toUpperCase());
    }
}
