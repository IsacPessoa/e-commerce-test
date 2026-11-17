package br.com.ecommerce.backend.service;

import br.com.ecommerce.backend.client.CepClient;
import br.com.ecommerce.backend.dto.CepResponse;
import br.com.ecommerce.backend.exception.InvalidCepException;
import br.com.ecommerce.backend.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CepService {

    private final CepClient cepClient;

    public CepResponse lookup(String rawCep) {
        String cep = rawCep.replace("-", "").trim();

        if (!cep.matches("\\d{8}")) {
            throw new InvalidCepException("CEP must have 8 digits, e.g. 01310-100");
        }

        return cepClient.lookup(cep)
                .orElseThrow(() -> new ResourceNotFoundException("CEP not found: " + cep));
    }
}
