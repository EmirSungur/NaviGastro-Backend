package com.navigastro.backend.config;

import com.navigastro.backend.exception.ErrorCode;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * API sözleşmesini (OpenAPI) frontend tip üretimi için doğru hâle getirir:
 *
 * <ul>
 *   <li>Yanıt kayıtlarında (record) her alan zorunludur; yalnızca {@code @Nullable} olanlar {@code null} olabilir.
 *       Böylece üretilen TypeScript tipleri gerçeği söyler (alan "belki yok" değil, "belki null").
 *   <li>Hata yanıtı ve hata kodları ({@link ErrorCode}) sözleşmeye eklenir; frontend her kodun çevirisi olduğunu
 *       derleme/test zamanında doğrulayabilir.
 * </ul>
 */
@Configuration
public class OpenApiConfig {

    private static final String DTO_PACKAGE = "com.navigastro.backend.dto.";

    @Bean
    OpenApiCustomizer contractCustomizer() {
        return openApi -> {
            Map<String, Schema> schemas = openApi.getComponents().getSchemas();
            for (Map.Entry<String, Schema> entry : List.copyOf(schemas.entrySet())) {
                applyRequiredAndNullable(entry.getKey(), entry.getValue());
            }
            addErrorSchemas(openApi);
        };
    }

    private void applyRequiredAndNullable(String name, Schema<?> schema) {
        if (schema.getProperties() == null) {
            return;
        }
        if (name.endsWith("Request")) {
            // İstek gövdesi: Bean Validation'ın zorunlu işaretlediği alanlar dışındakiler hem isteğe bağlı hem null
            // olabilir (backend'de null "değiştirme/temizle" anlamına gelir).
            Set<String> mandatory = schema.getRequired() == null ? Set.of() : Set.copyOf(schema.getRequired());
            for (Map.Entry<String, Schema> prop : ((Map<String, Schema>) schema.getProperties()).entrySet()) {
                if (!mandatory.contains(prop.getKey())) {
                    prop.setValue(makeNullable(prop.getValue()));
                }
            }
            return;
        }
        boolean isResponse = name.endsWith("Response") || name.equals("RestaurantSummary") || name.equals("UserRef");
        if (!isResponse) {
            return;
        }

        Set<String> nullable = nullableComponents(name);
        List<String> required = new ArrayList<>();
        for (Map.Entry<String, Schema> prop : ((Map<String, Schema>) schema.getProperties()).entrySet()) {
            required.add(prop.getKey());
            if (nullable.contains(prop.getKey())) {
                prop.setValue(makeNullable(prop.getValue()));
            }
        }
        schema.setRequired(required);
    }

    /** Kaydın {@code @Nullable} işaretli bileşen adları. Jenerik kayıtlar (PageResponse...) için boş döner. */
    private Set<String> nullableComponents(String schemaName) {
        Set<String> result = new LinkedHashSet<>();
        try {
            Class<?> cls = Class.forName(DTO_PACKAGE + schemaName);
            if (!cls.isRecord()) {
                return result;
            }
            for (RecordComponent rc : cls.getRecordComponents()) {
                boolean marked = rc.getAnnotatedType().isAnnotationPresent(Nullable.class)
                        || Arrays.stream(rc.getAnnotations()).anyMatch(a -> a.annotationType().equals(Nullable.class));
                if (marked) {
                    result.add(rc.getName());
                }
            }
        } catch (ClassNotFoundException ignored) {
            // Sınıfı olmayan (ör. PageResponseXxx gibi jenerik adlı) şemalar: işaretleme yok.
        }
        return result;
    }

    /** OpenAPI 3.1: tipe "null" ekler; $ref ise anyOf ile sarar. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private Schema<?> makeNullable(Schema<?> prop) {
        if (prop.get$ref() != null) {
            Schema wrapper = new Schema<>();
            wrapper.addAnyOfItem(prop);
            Schema nullSchema = new Schema<>();
            nullSchema.addType("null");
            wrapper.addAnyOfItem(nullSchema);
            return wrapper;
        }
        Set<String> types = prop.getTypes() != null ? new LinkedHashSet<>(prop.getTypes()) : new LinkedHashSet<>();
        if (types.isEmpty() && prop.getType() != null) {
            types.add(prop.getType());
        }
        types.add("null");
        prop.setTypes(types);
        prop.setType(null);
        return prop;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void addErrorSchemas(OpenAPI openApi) {
        StringSchema codes = new StringSchema();
        codes.setEnum(Arrays.stream(ErrorCode.values()).map(Enum::name).toList());
        openApi.getComponents().addSchemas("ErrorCode", codes);

        ObjectSchema error = new ObjectSchema();
        error.addProperty("timestamp", new StringSchema().format("date-time"));
        error.addProperty("status", new Schema<Integer>().type("integer").format("int32"));
        error.addProperty("error", new StringSchema());
        Schema codeRef = new Schema<>();
        codeRef.set$ref("#/components/schemas/ErrorCode");
        error.addProperty("code", codeRef);
        error.addProperty("params", new ObjectSchema().additionalProperties(new Schema<>()));
        error.setRequired(List.of("timestamp", "status", "error", "code", "params"));
        openApi.getComponents().addSchemas("ErrorResponse", error);
    }
}
