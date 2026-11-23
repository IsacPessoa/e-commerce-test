package br.com.ecommerce.backend.it;

import br.com.ecommerce.backend.it.Api.Auth;
import br.com.ecommerce.backend.it.Api.Res;
import br.com.ecommerce.backend.it.Fixtures.Item;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static br.com.ecommerce.backend.it.Api.map;
import static org.assertj.core.api.Assertions.assertThat;

class PhotosIT extends AbstractIT {

    private static byte[] image(String format, int width, int height) {
        try {
            BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
            for (int x = 0; x < width; x++) {
                for (int y = 0; y < height; y++) {
                    img.setRGB(x, y, (x * 7 + y * 13) & 0xFFFFFF);
                }
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(img, format, out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private Res upload(Item item, Auth auth, String filename, String contentType, byte[] bytes) {
        return api().upload("/api/admin/products/" + item.productId() + "/images", auth, filename, contentType, bytes, null);
    }

    private Res png(Item item) {
        return upload(item, fixtures().admin(), "foto.png", "image/png", image("png", 40, 50));
    }

    private Path fileOf(String url) {
        return uploadsDir().resolve(url.substring("/api/images/".length()));
    }

    private int photos(Item item) {
        return jdbc.queryForObject("select count(*) from product_images where product_id = ?", Integer.class,
                item.productId());
    }

    @Test
    void anAdminUploadsAPngAndAJpegAndAnyoneCanSeeThem() throws Exception {
        Item item = fixtures().product("50.00", 3);

        Res a = api().upload("/api/admin/products/" + item.productId() + "/images", fixtures().admin(),
                "qualquer-nome.exe", "application/octet-stream", image("png", 40, 50), "Frente");
        Res b = upload(item, fixtures().admin(), "b.jpg", "image/jpeg", image("jpg", 40, 50));

        assertThat(a.status()).isEqualTo(201);
        assertThat(a.<String>at("$.url")).matches("/api/images/[0-9a-f]{32}\\.png")
                .as("the extension comes from the content, never from the client's file name");
        assertThat(a.<String>at("$.alt")).isEqualTo("Frente");
        assertThat(b.<String>at("$.url")).endsWith(".jpg");
        assertThat(Files.exists(fileOf(a.at("$.url")))).isTrue();

        MvcResult served = mockMvc.perform(MockMvcRequestBuilders.get((String) a.at("$.url"))).andReturn();
        assertThat(served.getResponse().getStatus()).as("public, no login").isEqualTo(200);
        assertThat(served.getResponse().getContentType()).isEqualTo("image/png");
        assertThat(served.getResponse().getHeader("Cache-Control")).contains("immutable").contains("public");
        assertThat(served.getResponse().getHeader("X-Content-Type-Options")).isEqualTo("nosniff");
        assertThat(served.getResponse().getContentAsByteArray()).isEqualTo(Files.readAllBytes(fileOf(a.at("$.url"))));

        Res product = api().get("/api/products/" + item.productId(), Auth.NONE);
        assertThat(product.<List<String>>at("$.images[*].url")).containsExactly(a.at("$.url"), b.at("$.url"));
    }

    @Test
    void onlyAdminsCanUploadReorderOrDelete() {
        Item item = fixtures().product("50.00", 3);
        Auth customer = fixtures().customer().auth();
        String base = "/api/admin/products/" + item.productId() + "/images";

        assertThat(upload(item, Auth.NONE, "a.png", "image/png", image("png", 10, 10)).status()).isEqualTo(401);
        assertThat(upload(item, customer, "a.png", "image/png", image("png", 10, 10)).status()).isEqualTo(403);
        assertThat(api().put(base + "/order", customer, map("imageIds", List.of(1))).status()).isEqualTo(403);
        assertThat(api().delete(base + "/1", customer).status()).isEqualTo(403);
        assertThat(photos(item)).isZero();
    }

    @Test
    void whatIsNotARealJpegPngOrWebpIsRefused() {
        Item item = fixtures().product("50.00", 3);
        Auth admin = fixtures().admin();
        byte[] truncated = Arrays.copyOf(image("png", 200, 200), 150);

        assertThat(upload(item, admin, "texto.jpg", "image/jpeg", "isto nao e uma imagem".getBytes(StandardCharsets.UTF_8))
                .status()).as("text pretending to be a jpg").isEqualTo(400);
        assertThat(upload(item, admin, "vazio.png", "image/png", new byte[0]).status()).as("empty").isEqualTo(400);
        assertThat(upload(item, admin, "x.png", "image/png",
                "<svg xmlns=\"http://www.w3.org/2000/svg\"><script>alert(1)</script></svg>".getBytes(StandardCharsets.UTF_8))
                .status()).as("svg can carry scripts").isEqualTo(400);
        assertThat(upload(item, admin, "cortada.png", "image/png", truncated).status()).as("cut short").isEqualTo(400);
        assertThat(upload(item, admin, "larga.png", "image/png", image("png", 8100, 4)).status())
                .as("wider than 8000 px").isEqualTo(400);
        assertThat(api().upload("/api/admin/products/" + item.productId() + "/images", admin, "a.png", "image/png",
                image("png", 10, 10), "x".repeat(256)).status()).as("alt text too long").isEqualTo(400);
        assertThat(photos(item)).isZero();
    }

    @Test
    void aRefusedUploadLeavesNoFileBehind() throws Exception {
        Item item = fixtures().product("50.00", 3);
        long before = Files.list(uploadsDir()).count();

        upload(item, fixtures().admin(), "x.jpg", "image/jpeg", "nada".getBytes(StandardCharsets.UTF_8));
        upload(item, fixtures().admin(), "y.png", "image/png", Arrays.copyOf(image("png", 100, 100), 120));

        assertThat(Files.list(uploadsDir()).count()).isEqualTo(before);
    }

    @Test
    void aProductHoldsAtMostEightPhotos() {
        Item item = fixtures().product("50.00", 3);
        for (int i = 0; i < 8; i++) {
            assertThat(png(item).status()).isEqualTo(201);
        }

        assertThat(png(item).status()).isEqualTo(400);
        assertThat(photos(item)).isEqualTo(8);
    }

    @Test
    void uploadingToAMissingProductIsANotFound() {
        assertThat(api().upload("/api/admin/products/999999999/images", fixtures().admin(), "a.png", "image/png",
                image("png", 10, 10), null).status()).isEqualTo(404);
    }

    @Test
    void theFirstPhotoIsTheMainOneAndReorderingMovesIt() {
        Item item = fixtures().product("50.00", 3);
        List<Integer> ids = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            ids.add(png(item).at("$.id"));
        }
        String base = "/api/admin/products/" + item.productId() + "/images/order";
        Auth admin = fixtures().admin();

        Res moved = api().put(base, admin, map("imageIds", List.of(ids.get(2), ids.get(0), ids.get(1))));

        assertThat(moved.status()).isEqualTo(200);
        assertThat(moved.<List<Integer>>at("$[*].id")).containsExactly(ids.get(2), ids.get(0), ids.get(1));
        assertThat(api().get("/api/products/" + item.productId(), Auth.NONE).<List<Integer>>at("$.images[*].id"))
                .containsExactly(ids.get(2), ids.get(0), ids.get(1));
        assertThat(api().put(base, admin, map("imageIds", List.of(ids.get(2), ids.get(0)))).status()).as("missing one").isEqualTo(400);
        assertThat(api().put(base, admin, map("imageIds", List.of(ids.get(2), ids.get(2), ids.get(0)))).status()).as("repeated").isEqualTo(400);
        assertThat(api().put(base, admin, map("imageIds", List.of(ids.get(2), ids.get(0), 999999999))).status()).as("foreign").isEqualTo(400);
        assertThat(api().put(base, admin, map("imageIds", List.of())).status()).isEqualTo(400);
    }

    @Test
    void deletingAPhotoRemovesTheRowAndTheFileButOnlyForTheRightProduct() {
        Item item = fixtures().product("50.00", 3);
        Item other = fixtures().product("50.00", 3);
        Res photo = png(item);
        int id = photo.at("$.id");
        Path file = fileOf(photo.at("$.url"));
        assertThat(Files.exists(file)).isTrue();

        assertThat(api().delete("/api/admin/products/" + other.productId() + "/images/" + id, fixtures().admin()).status())
                .as("through another product").isEqualTo(404);
        assertThat(Files.exists(file)).isTrue();

        assertThat(api().delete("/api/admin/products/" + item.productId() + "/images/" + id, fixtures().admin()).status())
                .isEqualTo(204);
        assertThat(photos(item)).isZero();
        assertThat(Files.exists(file)).isFalse();
        assertThat(api().get((String) photo.at("$.url"), Auth.NONE).status()).isEqualTo(404);
        assertThat(api().delete("/api/admin/products/" + item.productId() + "/images/" + id, fixtures().admin()).status())
                .isEqualTo(404);
    }

    @Test
    void imageKeysThatAreNotOurOwnNeverReachTheDisk() {
        for (String key : List.of("nao-existe.png", "00000000000000000000000000000000.png",
                "00000000000000000000000000000000.exe", "..%2F..%2Fapplication.yml", "%2e%2e%2fsecret", "a%2Fb.png")) {
            int status = api().get("/api/images/" + key, Auth.NONE).status();
            assertThat(status).as("key %s", key).isIn(400, 404);
        }
    }

    @Test
    void anInactiveProductsPhotosAreStillServedByKeyButTheProductIsHidden() {
        // The photo URL is an unguessable key; hiding the product does not need to break links already out there.
        Item item = fixtures().product("50.00", 3);
        Res photo = png(item);

        api().patch("/api/admin/products/" + item.productId() + "/active", fixtures().admin(), map("active", false));

        assertThat(api().get("/api/products/" + item.productId(), Auth.NONE).status()).isEqualTo(404);
        assertThat(api().get((String) photo.at("$.url"), Auth.NONE).status()).isEqualTo(200);
        assertThat(api().postRaw("/api/admin/products/" + item.productId() + "/images", fixtures().admin(),
                MediaType.APPLICATION_JSON, "{}").status()).as("JSON is not a multipart upload").isIn(400, 415);
    }
}
