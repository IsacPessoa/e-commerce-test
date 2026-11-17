package br.com.ecommerce.backend.client;

import br.com.ecommerce.backend.dto.CepResponse;
import br.com.ecommerce.backend.exception.ExternalServiceException;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Optional;

@Component
public class ViaCepClient implements CepClient {

    private final RestClient restClient;

    public ViaCepClient(@Value("${viacep.base-url:https://viacep.com.br/ws}") String baseUrl) {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .build();

        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofSeconds(5));

        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .build();
    }

    @Override
    public Optional<CepResponse> lookup(String cep) {
        try {
            ViaCepPayload payload = restClient.get()
                    .uri("/{cep}/json/", cep)
                    .retrieve()
                    .body(ViaCepPayload.class);

            if (payload == null || payload.erro() != null) {
                return Optional.empty();
            }

            return Optional.of(new CepResponse(
                    payload.cep(), payload.logradouro(), payload.bairro(), payload.localidade(), payload.uf()));
        } catch (RestClientException ex) {
            throw new ExternalServiceException("CEP lookup service is unavailable, try again later");
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record ViaCepPayload(
            String cep,
            String logradouro,
            String bairro,
            String localidade,
            String uf,
            Object erro
    ) {
    }
}
