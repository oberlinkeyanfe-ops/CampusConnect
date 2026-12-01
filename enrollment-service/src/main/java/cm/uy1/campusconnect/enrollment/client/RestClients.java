package cm.uy1.campusconnect.enrollment.client;

import java.util.function.Supplier;

import org.springframework.boot.web.client.ClientHttpRequestFactories;
import org.springframework.boot.web.client.ClientHttpRequestFactorySettings;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import cm.uy1.campusconnect.enrollment.config.ClientsProperties;
import cm.uy1.campusconnect.enrollment.exception.ApiException;

/** Construction des clients REST et traduction des pannes distantes en erreurs de l'API. */
final class RestClients {

    private RestClients() {
    }

    static RestClient create(RestClient.Builder builder, String baseUrl, ClientsProperties properties) {
        ClientHttpRequestFactorySettings settings = ClientHttpRequestFactorySettings.DEFAULTS
                .withConnectTimeout(properties.connectTimeout())
                .withReadTimeout(properties.readTimeout());
        return builder.baseUrl(baseUrl)
                .requestFactory(ClientHttpRequestFactories.get(settings))
                .build();
    }

    /**
     * Les erreurs metier deja traduites (404) remontent telles quelles ; un refus d'acces du service
     * distant devient un 403 ; toute autre panne (5xx, delai depasse, service arrete) un 503.
     */
    static <T> T call(String service, Supplier<T> request) {
        try {
            T body = request.get();
            if (body == null) {
                throw ApiException.upstreamUnavailable(service);
            }
            return body;
        } catch (ApiException e) {
            throw e;
        } catch (RestClientResponseException e) {
            int status = e.getStatusCode().value();
            if (status == HttpStatus.UNAUTHORIZED.value() || status == HttpStatus.FORBIDDEN.value()) {
                throw ApiException.forbidden();
            }
            throw ApiException.upstreamUnavailable(service);
        } catch (RestClientException e) {
            throw ApiException.upstreamUnavailable(service);
        }
    }
}
