package com.portfolio.ledger.adapter.in.web;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.ArraySchema;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Errors are part of this API's contract, not an afterthought: every failure answers with
 * RFC 7807 problem+json. springdoc only describes what the controller signatures state,
 * and those return the success bodies, so the error shape would be missing from the
 * published description — and therefore from the TypeScript types generated out of it.
 *
 * <p>Declaring it once here rather than annotating every handler keeps the controllers
 * free of documentation noise and makes it impossible for one endpoint to forget.
 */
@Configuration
class OpenApiConfig {

    private static final String PROBLEM_DETAIL = "ProblemDetail";
    private static final String PROBLEM_JSON = "application/problem+json";

    @Bean
    OpenApiCustomizer ledgerOpenApi() {
        return openApi -> {
            openApi.info(new Info()
                    .title("Ledger API")
                    .version("0.1.0")
                    .description("Double-entry ledger service. Every error responds as RFC 7807 problem+json."));

            Components components = openApi.getComponents() == null ? new Components() : openApi.getComponents();
            components.addSchemas(PROBLEM_DETAIL, problemDetailSchema());
            openApi.setComponents(components);

            ApiResponse problemResponse = new ApiResponse()
                    .description("An error, described as RFC 7807 problem details.")
                    .content(new Content().addMediaType(PROBLEM_JSON,
                            new MediaType().schema(new Schema<>().$ref("#/components/schemas/" + PROBLEM_DETAIL))));

            openApi.getPaths().values().forEach(pathItem ->
                    pathItem.readOperations().forEach(operation ->
                            operation.getResponses().addApiResponse("default", problemResponse)));
        };
    }

    /**
     * Mirrors Spring's ProblemDetail plus the `errors` array the validation handler adds.
     * Only `status` is guaranteed present, which is why the rest stay optional.
     */
    private static Schema<?> problemDetailSchema() {
        return new ObjectSchema()
                .description("RFC 7807 problem details.")
                .addProperty("type", new StringSchema().format("uri"))
                .addProperty("title", new StringSchema())
                .addProperty("status", new IntegerSchema().format("int32"))
                .addProperty("detail", new StringSchema())
                .addProperty("instance", new StringSchema().format("uri"))
                .addProperty("errors", new ArraySchema().items(new StringSchema())
                        .description("Field-level messages, present only on validation failures."))
                .addRequiredItem("status");
    }
}
