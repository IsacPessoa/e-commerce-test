package br.com.ecommerce.backend.config;

import br.com.ecommerce.backend.dto.CreateProductRequest;
import br.com.ecommerce.backend.dto.CreateProductVariationRequest;
import br.com.ecommerce.backend.dto.PromotionRequest;
import br.com.ecommerce.backend.entity.User;
import br.com.ecommerce.backend.repository.ProductRepository;
import br.com.ecommerce.backend.repository.UserRepository;
import br.com.ecommerce.backend.service.CatalogAdminService;
import br.com.ecommerce.backend.service.PromotionAdminService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Fills an empty store with a small sample catalog so a fresh {@code docker compose up} shows something to browse.
 * <p>
 * Off by default ({@code app.demo-data.enabled}). It goes through the same services the admin screens use, so the
 * stock ledger and every other invariant hold for the sample data too. It only runs when there are no products at
 * all: restarting, or pointing it at a database that already has a catalog, changes nothing.
 */
@Slf4j
@Component
@Order(2) // after AdminBootstrap, which creates the actor the stock ledger needs
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.demo-data.enabled", havingValue = "true")
public class DemoDataLoader implements ApplicationRunner {

    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final CatalogAdminService catalog;
    private final PromotionAdminService promotions;

    @Value("${app.admin.email:}")
    private String adminEmail;

    @Override
    public void run(ApplicationArguments args) {
        if (productRepository.count() > 0) {
            log.info("Demo data skipped: the catalog is not empty");
            return;
        }
        User admin = userRepository.findByEmail(adminEmail).orElse(null);
        if (admin == null) {
            log.warn("Demo data skipped: administrator {} does not exist", adminEmail);
            return;
        }

        var tshirt = product(admin, "Camiseta Básica Algodão", "Roupas", "89.90",
                "Algodão penteado de 180 g/m², caimento reto e gola reforçada. A peça que combina com tudo.",
                "CAM", List.of("Branco", "Preto", "Azul"), List.of("P", "M", "G", "GG"), 12);
        product(admin, "Calça Alfaiataria Leve", "Roupas", "229.90",
                "Tecido fluido com elástico interno. Serve para o escritório e para o fim de semana.",
                "CAL", List.of("Bege", "Preto"), List.of("38", "40", "42", "44"), 8);
        product(admin, "Vestido Midi Linho", "Roupas", "279.90",
                "Linho misto com forro, botões na frente e bolsos laterais.",
                "VES", List.of("Terracota", "Off-white"), List.of("P", "M", "G"), 6);
        product(admin, "Tênis Urbano Couro", "Calçados", "349.90",
                "Couro legítimo, solado de borracha e palmilha anatômica.",
                "TEN", List.of("Branco", "Caramelo"), List.of("37", "38", "39", "40", "41", "42"), 8);
        product(admin, "Sandália Rasteira", "Calçados", "159.90",
                "Tiras macias e solado flexível para o dia inteiro.",
                "SAN", List.of("Caramelo", "Preto"), List.of("35", "36", "37", "38", "39"), 7);
        var bag = product(admin, "Bolsa Tote Lona", "Acessórios", "189.90",
                "Lona encerada, alça de couro e bolso interno com zíper.",
                "BOL", List.of("Areia", "Preto"), List.of(), 10);
        product(admin, "Boné Aba Curva", "Acessórios", "79.90",
                "Algodão com regulagem metálica atrás.",
                "BON", List.of("Marinho", "Verde"), List.of("P", "M", "G"), 9);
        // One item with almost no stock, to show the "only N left" notice and the sold-out size state.
        product(admin, "Cinto Couro Trançado", "Acessórios", "99.90",
                "Couro trançado à mão com fivela dourada. Edição limitada.",
                "CIN", List.of("Caramelo"), List.of("M"), 2);

        promotions.create(new PromotionRequest("Semana dos Acessórios", new BigDecimal("20.00"), null,
                LocalDateTime.now().plusDays(14), "Acessórios", List.of()));
        promotions.create(new PromotionRequest("Achados da semana", new BigDecimal("15.00"), null, null, null,
                List.of(tshirt, bag)));

        log.info("Demo data: sample catalog and promotions created");
    }

    /** Creates one product with a variation for every colour and size, and returns its id. */
    private Long product(User admin, String name, String category, String price, String description,
                         String skuPrefix, List<String> colors, List<String> sizes, int stockEach) {
        List<CreateProductVariationRequest> variations = new ArrayList<>();
        for (String color : colors) {
            for (String size : sizes.isEmpty() ? List.of("") : sizes) {
                String sku = (skuPrefix + "-" + color.substring(0, 2) + "-" + size).toLowerCase().replaceAll("-$", "");
                variations.add(new CreateProductVariationRequest(sku, size.isEmpty() ? null : size, color,
                        new BigDecimal(price), stockEach));
            }
        }
        return catalog.create(new CreateProductRequest(name, description, category, new BigDecimal(price), variations),
                admin).getId();
    }
}
