package taskmanager.assist;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.yaml.snakeyaml.Yaml;
import taskmanager.TestDatabase;
import tools.jackson.databind.JsonNode;

/** The published contract of the AI assistance (TASK-126, TASK-127) and the mapped routes must not drift apart. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
class AssistContractTest {
    private static final Path CONTRACT = Path.of("..", "contracts", "assist.openapi.yaml");

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        TestDatabase.register(registry);
    }

    @Autowired @org.springframework.beans.factory.annotation.Qualifier("requestMappingHandlerMapping") RequestMappingHandlerMapping mappings;

    @SuppressWarnings("unchecked")
    private static Set<String> documented() throws IOException {
        Map<String, Object> document = new Yaml().load(Files.readString(CONTRACT));
        Set<String> operations = new TreeSet<>();
        Map<String, Map<String, Object>> paths = (Map<String, Map<String, Object>>) document.get("paths");
        for (var path : paths.entrySet()) {
            for (String method : path.getValue().keySet()) {
                if (Set.of("get", "post", "put", "delete", "patch").contains(method)) {
                    operations.add(method.toUpperCase() + " /api/v1" + path.getKey().replaceAll("\\{[^}]+}", "{id}"));
                }
            }
        }
        return operations;
    }

    private Set<String> mapped() {
        Set<String> operations = new TreeSet<>();
        for (var entry : mappings.getHandlerMethods().entrySet()) {
            if (!entry.getValue().getBeanType().getName().startsWith("taskmanager.assist.")) {
                continue;
            }
            RequestMappingInfo info = entry.getKey();
            for (String pattern : info.getPatternValues()) {
                for (RequestMethod method : info.getMethodsCondition().getMethods()) {
                    operations.add(method + " " + pattern.replaceAll("\\{[^}]+}", "{id}"));
                }
            }
        }
        return operations;
    }

    @Test
    void everyMappedRouteIsDocumentedAndEveryDocumentedRouteExists() throws IOException {
        Set<String> mapped = mapped();
        assertEquals(9, mapped.size(), mapped.toString());
        assertEquals(mapped, documented());
    }

    /** What the contract demands of an operation: its required query parameters and the required properties of its body. */
    private record Demands(Set<String> queryParameters, Set<String> bodyProperties) {
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Demands> demands() throws IOException {
        Map<String, Object> document = new Yaml().load(Files.readString(CONTRACT));
        Map<String, Object> components = (Map<String, Object>) ((Map<String, Object>) document.get("components")).get("parameters");
        Map<String, Demands> operations = new TreeMap<>();
        Map<String, Map<String, Object>> paths = (Map<String, Map<String, Object>>) document.get("paths");
        for (Map<String, Object> path : paths.values()) {
            List<Map<String, Object>> shared = (List<Map<String, Object>>) path.getOrDefault("parameters", List.of());
            for (var entry : path.entrySet()) {
                if (!Set.of("get", "post", "put", "delete", "patch").contains(entry.getKey())) {
                    continue;
                }
                Map<String, Object> operation = (Map<String, Object>) entry.getValue();
                Set<String> queries = new TreeSet<>();
                List<Map<String, Object>> parameters = new ArrayList<>(shared);
                parameters.addAll((List<Map<String, Object>>) operation.getOrDefault("parameters", List.of()));
                for (Map<String, Object> parameter : parameters) {
                    Map<String, Object> resolved = parameter;
                    if (parameter.containsKey("$ref")) {
                        String name = ((String) parameter.get("$ref")).substring("#/components/parameters/".length());
                        resolved = (Map<String, Object>) components.get(name);
                    }
                    if ("query".equals(resolved.get("in")) && Boolean.TRUE.equals(resolved.get("required"))) {
                        queries.add((String) resolved.get("name"));
                    }
                }
                Set<String> properties = new TreeSet<>();
                Map<String, Object> body = (Map<String, Object>) operation.get("requestBody");
                if (body != null) {
                    Map<String, Object> content = (Map<String, Object>) ((Map<String, Object>) body.get("content")).get("application/json");
                    Map<String, Object> schema = (Map<String, Object>) content.get("schema");
                    properties.addAll((List<String>) schema.getOrDefault("required", List.of()));
                }
                operations.put((String) operation.get("operationId"), new Demands(queries, properties));
            }
        }
        return operations;
    }

    private static JsonNode caseOf(JsonNode catalog, String reference) {
        String[] parts = reference.split("\\.", 3);
        JsonNode list = catalog.get(parts[0]).get(parts[1]);
        for (JsonNode candidate : list) {
            if (candidate.get("case").asString().equals(parts[2])) {
                return candidate;
            }
        }
        throw new AssertionError("the catalog has no case " + reference);
    }

    /**
     * TASK-149 (F6, rule 6): every operation of contracts/assist.openapi.yaml has at least one case in the shared catalog, and
     * every input the contract calls required has a case that leaves exactly it out: a missing query parameter answers 400
     * {@code request.invalid} before any object is looked at, a missing body property names {@code <name>.invalid}. A new
     * operation or a new required input fails this test until the catalog covers it, so server and stand in cannot drift
     * apart over an input nobody listed.
     */
    @Test
    void everyOperationAndEveryRequiredInputOfTheContractHasACaseInTheSharedCatalog() throws IOException {
        JsonNode catalog = AssistCatalog.read();
        Map<String, Demands> demands = demands();
        assertEquals(9, demands.size(), demands.keySet().toString());
        JsonNode coverage = catalog.get("coverage");
        List<String> listed = new ArrayList<>();
        coverage.propertyNames().forEach(listed::add);
        assertEquals(new TreeSet<>(demands.keySet()), new TreeSet<>(listed), "the catalog covers exactly the operations of the contract");
        List<String> failures = new ArrayList<>();
        for (var operation : demands.entrySet()) {
            JsonNode covered = coverage.get(operation.getKey());
            if (covered.get("cases").isEmpty()) {
                failures.add(operation.getKey() + ": no case at all");
            }
            for (JsonNode reference : covered.get("cases")) {
                caseOf(catalog, reference.asString());
            }
            Set<String> required = new TreeSet<>(operation.getValue().queryParameters());
            required.addAll(operation.getValue().bodyProperties());
            List<String> named = new ArrayList<>();
            covered.get("required").propertyNames().forEach(named::add);
            assertEquals(required, new TreeSet<>(named), operation.getKey() + ": every required input has its case, and no case names an input the contract does not demand");
            for (String input : required) {
                JsonNode expected = caseOf(catalog, covered.get("required").get(input).asString());
                if (expected.get("status").asInt() != 400 || !"request.invalid".equals(expected.get("code").asString())) {
                    failures.add(operation.getKey() + " " + input + ": the case must answer 400 request.invalid");
                }
                if (operation.getValue().bodyProperties().contains(input)) {
                    JsonNode violations = expected.get("violations");
                    boolean listedViolation = false;
                    if (violations != null) {
                        for (JsonNode violation : violations) {
                            listedViolation |= violation.asString().equals(input + ".invalid");
                        }
                    }
                    if (!listedViolation) {
                        failures.add(operation.getKey() + " " + input + ": the case must list " + input + ".invalid");
                    }
                }
            }
        }
        assertEquals(List.of(), failures);
    }
}
