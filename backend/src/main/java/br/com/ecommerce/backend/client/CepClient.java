package br.com.ecommerce.backend.client;

import br.com.ecommerce.backend.dto.CepResponse;

import java.util.Optional;

public interface CepClient {

    Optional<CepResponse> lookup(String cep);
}
