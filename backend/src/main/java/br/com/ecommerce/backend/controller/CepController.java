package br.com.ecommerce.backend.controller;

import br.com.ecommerce.backend.dto.CepResponse;
import br.com.ecommerce.backend.service.CepService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/cep")
@RequiredArgsConstructor
public class CepController {

    private final CepService cepService;

    @GetMapping("/{cep}")
    public CepResponse lookup(@PathVariable String cep) {
        return cepService.lookup(cep);
    }
}
