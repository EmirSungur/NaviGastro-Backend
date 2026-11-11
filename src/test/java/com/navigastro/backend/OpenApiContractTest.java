package com.navigastro.backend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * API sözleşmesi bekçisi. Backend'in gerçek API şeklini (springdoc) {@code openapi/openapi.json} ile karşılaştırır.
 * API değişirse bu test kırılır; böylece değişiklik fark edilmeden frontend ile ayrışamaz.
 *
 * <p>Bilerek değiştirdiyseniz: {@code ./mvnw test -Dopenapi.update=true} ile dosyayı güncelleyin, sonra frontend'de
 * {@code npm run gen:api} çalıştırıp tipleri yeniden üretin.
 */
@SpringBootTest
@AutoConfigureMockMvc
class OpenApiContractTest {

    private static final Path SPEC = Path.of("openapi", "openapi.json");

    @Autowired MockMvc mvc;

    @Test
    void committedSpecMatchesRunningApi() throws Exception {
        String raw = mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

        JsonMapper mapper = JsonMapper.builder()
                .enable(SerializationFeature.INDENT_OUTPUT)
                .enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS)
                .build();
        JsonNode node = mapper.readTree(raw);
        // Sunucu adresi isteğe göre değişir; sözleşmenin parçası değildir.
        if (node instanceof ObjectNode obj) {
            obj.remove("servers");
        }
        // Anahtarlar sıralı yazılsın ki çıktı deterministik olsun.
        Object sorted = sort(mapper.convertValue(node, Object.class));
        String actual = mapper.writeValueAsString(sorted) + System.lineSeparator();

        if (Boolean.getBoolean("openapi.update") || !Files.exists(SPEC)) {
            Files.createDirectories(SPEC.getParent());
            Files.writeString(SPEC, actual, StandardCharsets.UTF_8);
            return;
        }
        String expected = Files.readString(SPEC, StandardCharsets.UTF_8);
        assertEquals(
                expected.replace("\r\n", "\n"),
                actual.replace("\r\n", "\n"),
                "API sözleşmesi değişti. Bilerek yaptıysanız: ./mvnw test -Dopenapi.update=true, sonra frontend'de npm run gen:api");
    }

    @SuppressWarnings("unchecked")
    private static Object sort(Object value) {
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> sorted = new TreeMap<>();
            map.forEach((k, v) -> sorted.put(String.valueOf(k), sort(v)));
            return sorted;
        }
        if (value instanceof Iterable<?> list) {
            java.util.List<Object> out = new java.util.ArrayList<>();
            list.forEach(v -> out.add(sort(v)));
            return out;
        }
        return value;
    }
}
