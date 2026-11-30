package br.com.ecommerce.backend.it;

import com.jayway.jsonpath.JsonPath;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.Map;

/** Thin wrapper over MockMvc so tests read like the API calls they make. */
public final class Api {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    /** Who is calling: a logged-in user (bearer token), a visitor with a guest cart (X-Cart-Token), or nobody. */
    public record Auth(String bearer, String cartToken) {
        public static final Auth NONE = new Auth(null, null);

        public static Auth user(String token) {
            return new Auth(token, null);
        }

        public static Auth guest(String cartToken) {
            return new Auth(null, cartToken);
        }
    }

    public record Res(int status, String body, String contentType, String retryAfter) {

        public <T> T at(String path) {
            return JsonPath.read(body, path);
        }

        /** Numbers come back as Integer, Double or BigDecimal depending on the JSON; compare them as money. */
        public BigDecimal money(String path) {
            Object value = JsonPath.read(body, path);
            return value == null ? null : new BigDecimal(value.toString());
        }

        /** First element of a JsonPath that returns a list, e.g. a filter like {@code $.items[?(@.sku=='X')].quantity}. */
        public <T> T first(String path) {
            java.util.List<T> all = JsonPath.read(body, path);
            return all.isEmpty() ? null : all.get(0);
        }

        public boolean isNull(String path) {
            return JsonPath.read(body, path) == null;
        }

        public String message() {
            try {
                return JsonPath.read(body, "$.message");
            } catch (Exception e) {
                return body;
            }
        }
    }

    private final MockMvc mvc;

    Api(MockMvc mvc) {
        this.mvc = mvc;
    }

    public Res get(String path, Auth auth) {
        return send(MockMvcRequestBuilders.request(HttpMethod.GET, path), auth);
    }

    public Res post(String path, Auth auth, Object body) {
        return send(withBody(MockMvcRequestBuilders.request(HttpMethod.POST, path), body), auth);
    }

    public Res put(String path, Auth auth, Object body) {
        return send(withBody(MockMvcRequestBuilders.request(HttpMethod.PUT, path), body), auth);
    }

    public Res patch(String path, Auth auth, Object body) {
        return send(withBody(MockMvcRequestBuilders.request(HttpMethod.PATCH, path), body), auth);
    }

    public Res delete(String path, Auth auth) {
        return send(MockMvcRequestBuilders.request(HttpMethod.DELETE, path), auth);
    }

    public Res upload(String path, Auth auth, String filename, String contentType, byte[] bytes, String alt) {
        var request = MockMvcRequestBuilders.multipart(path)
                .file(new MockMultipartFile("file", filename, contentType, bytes));
        if (alt != null) {
            request.param("alt", alt);
        }
        return send(request, auth);
    }

    /** A POST whose body is not JSON at all, for the "wrong content type" cases. */
    public Res postRaw(String path, Auth auth, MediaType type, String content) {
        return send(MockMvcRequestBuilders.request(HttpMethod.POST, path).contentType(type).content(content), auth);
    }

    private MockHttpServletRequestBuilder withBody(MockHttpServletRequestBuilder builder, Object body) {
        String json = body instanceof String text ? text : JSON.writeValueAsString(body);
        return builder.contentType(MediaType.APPLICATION_JSON).content(json);
    }

    private Res send(AbstractMockHttpServletRequestBuilder<?> builder, Auth auth) {
        if (auth.bearer() != null) {
            builder.header("Authorization", "Bearer " + auth.bearer());
        }
        if (auth.cartToken() != null) {
            builder.header("X-Cart-Token", auth.cartToken());
        }
        try {
            MvcResult result = mvc.perform(builder).andReturn();
            return new Res(result.getResponse().getStatus(), result.getResponse().getContentAsString(),
                    result.getResponse().getContentType(), result.getResponse().getHeader("Retry-After"));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /** Shortcut for the many tests that build a JSON body from pairs. */
    public static Map<String, Object> map(Object... pairs) {
        Map<String, Object> result = new java.util.LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            result.put((String) pairs[i], pairs[i + 1]);
        }
        return result;
    }
}
