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
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;
import tools.jackson.databind.JsonNode;

/**
 * TASK-149 (F6): the input catalog contracts/cases/assist-inputs.json names, for every operation of the contract, its path
 * variables, query parameters and body properties, and holds a case of every class for each of them. The lists are compared with
 * contracts/assist.openapi.yaml, so a new route, parameter or property fails this test until its cases exist; and the classes are
 * the ones the stand in of the browser tests and the real server were measured with. The test needs no server: the cases themselves
 * run in {@code AssistDocumentsApiTest} and {@code AssistApiTest} against the server and in {@code assist-cases.test.mjs} against the
 * stand in.
 */
class AssistInputsCoverageTest {
    private static final Path CONTRACT = Path.of("..", "contracts", "assist.openapi.yaml");

    /** A path variable of the type UUID, in the forms the conversion of Spring meets. */
    static final List<String> UUID_CLASSES = List.of("not_a_uuid", "unknown", "upper_case", "with_spaces", "too_long", "blank", "with_a_no_break_space",
        "with_an_information_separator", "unknown_without_leading_zeros", "unknown_with_a_sign", "unknown_with_unicode_digits");

    /** A path variable of the type long. */
    static final List<String> NUMBER_CLASSES = List.of("not_a_number", "zero", "negative", "beyond_a_long", "beyond_an_int", "the_largest_long", "with_a_fraction",
        "with_leading_zeros", "with_a_sign", "hexadecimal", "with_spaces", "with_an_inner_space", "blank", "with_a_no_break_space", "with_an_information_separator",
        "negative_hexadecimal", "with_unicode_digits");

    /** A query parameter of the type int. */
    static final List<String> QUERY_NUMBER_CLASSES = List.of("repeated_first_valid", "repeated_first_invalid", "repeated_equal", "with_a_comma", "empty", "missing",
        "with_spaces", "with_an_inner_space", "with_a_sign", "hexadecimal", "with_a_fraction", "beyond_an_int", "zero", "negative", "with_leading_zeros",
        "capitalized_name", "hexadecimal_without_digits", "negative_hexadecimal", "signed_hexadecimal", "hash_hexadecimal", "capital_hexadecimal",
        "with_a_no_break_space", "with_a_vertical_tab", "with_an_information_separator", "with_unicode_digits", "with_an_inner_hash");

    /** A query parameter of the type String. */
    static final List<String> QUERY_TEXT_CLASSES = List.of("empty", "capitalized", "with_a_space", "repeated", "repeated_equal", "with_a_comma");

    /** A body property of a whole number. */
    static final List<String> NUMBER_PROPERTY_CLASSES = List.of("as_a_string", "as_a_decimal_string", "as_a_padded_string", "as_a_signed_string", "as_a_hex_string",
        "as_an_empty_string", "as_a_text", "as_a_fraction", "as_a_whole_fraction", "true", "false", "null", "an_array", "an_object", "beyond_an_int", "beyond_a_long",
        "far_beyond_an_int_as_a_fraction", "negative", "zero", "negative_fraction", "as_the_text_null", "as_a_string_of_unicode_digits",
        "as_a_string_with_a_no_break_space", "as_a_string_with_a_leading_zero", "as_a_string_with_an_exponent", "as_a_string_of_negative_zero",
        "as_a_string_with_an_inner_space", "as_a_string_with_a_vertical_tab");

    /** A body property of a text. */
    static final List<String> TEXT_PROPERTY_CLASSES = List.of("a_number", "true", "an_array", "an_object");

    /** The body as a whole. */
    static final List<String> BODY_CLASSES = List.of("body_is_an_array", "body_is_an_array_of_the_object", "body_is_a_string", "body_is_a_number", "body_is_true",
        "body_is_null", "body_is_an_empty_object", "body_with_an_unknown_property");

    /** What a route as a whole meets: another method, DELETE, a trailing slash, a tail no mapping names and a portal account. */
    static final List<String> ROUTE_CLASSES = List.of("with_delete", "with_a_trailing_slash", "portal_with_a_valid_request", "portal_with_a_malformed_id",
        "portal_with_another_method", "portal_with_an_unknown_tail");

    private record Parameter(String name, String in, String kind) {
    }

    private record Operation(String path, String method, List<Parameter> pathVariables, List<String> queries, Map<String, String> properties) {
    }

    private static String kind(Map<String, Object> schema) {
        Object type = schema.get("type");
        String text = type instanceof List<?> list ? list.toString() : String.valueOf(type);
        if (text.contains("integer")) {
            return "number";
        }
        return "uuid".equals(schema.get("format")) ? "uuid" : "text";
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Operation> operations() throws IOException {
        Map<String, Object> document = new Yaml().load(Files.readString(CONTRACT));
        Map<String, Map<String, Object>> shared = (Map<String, Map<String, Object>>) ((Map<String, Object>) document.get("components")).get("parameters");
        Map<String, Operation> operations = new TreeMap<>();
        Map<String, Map<String, Object>> paths = (Map<String, Map<String, Object>>) document.get("paths");
        Pattern variable = Pattern.compile("\\{([^}]+)}");
        for (var path : paths.entrySet()) {
            List<Map<String, Object>> common = (List<Map<String, Object>>) path.getValue().getOrDefault("parameters", List.of());
            for (var entry : path.getValue().entrySet()) {
                if (!Set.of("get", "post", "put", "delete", "patch").contains(entry.getKey())) {
                    continue;
                }
                Map<String, Object> operation = (Map<String, Object>) entry.getValue();
                List<Map<String, Object>> declared = new ArrayList<>(common);
                declared.addAll((List<Map<String, Object>>) operation.getOrDefault("parameters", List.of()));
                Map<String, Parameter> byName = new TreeMap<>();
                List<String> queries = new ArrayList<>();
                for (Map<String, Object> parameter : declared) {
                    Map<String, Object> resolved = parameter.containsKey("$ref")
                        ? shared.get(((String) parameter.get("$ref")).substring("#/components/parameters/".length())) : parameter;
                    Parameter read = new Parameter((String) resolved.get("name"), (String) resolved.get("in"), kind((Map<String, Object>) resolved.get("schema")));
                    if ("path".equals(read.in())) {
                        byName.put(read.name(), read);
                    } else if ("query".equals(read.in())) {
                        queries.add(read.name() + ":" + read.kind());
                    }
                }
                List<Parameter> variables = new ArrayList<>();
                Matcher found = variable.matcher(path.getKey());
                while (found.find()) {
                    variables.add(byName.get(found.group(1)));
                }
                Map<String, String> properties = new TreeMap<>();
                Map<String, Object> body = (Map<String, Object>) operation.get("requestBody");
                if (body != null) {
                    Map<String, Object> content = (Map<String, Object>) ((Map<String, Object>) body.get("content")).get("application/json");
                    Map<String, Map<String, Object>> declaredProperties = (Map<String, Map<String, Object>>) ((Map<String, Object>) content.get("schema")).get("properties");
                    declaredProperties.forEach((name, schema) -> properties.put(name, kind(schema)));
                }
                operations.put((String) operation.get("operationId"), new Operation(path.getKey(), entry.getKey().toUpperCase(), variables, queries, properties));
            }
        }
        return operations;
    }

    @Test
    void everyPathVariableQueryParameterAndBodyPropertyOfTheContractHasItsCasesInTheInputCatalog() throws IOException {
        JsonNode catalog = AssistCatalog.inputs();
        Set<String> cases = new TreeSet<>();
        catalog.get("cases").forEach(entry -> cases.add(entry.get("case").asString()));
        assertEquals(catalog.get("cases").size(), cases.size(), "every case has a name of its own");
        Map<String, Operation> operations = operations();
        assertEquals(9, operations.size(), operations.keySet().toString());
        Map<String, JsonNode> routes = new TreeMap<>();
        catalog.get("routes").forEach(route -> routes.put(route.get("operation").asString(), route));
        assertEquals(operations.keySet(), routes.keySet(), "the catalog names exactly the operations of the contract");
        List<String> failures = new ArrayList<>();
        for (var entry : operations.entrySet()) {
            Operation operation = entry.getValue();
            JsonNode route = routes.get(entry.getKey());
            String key = route.get("key").asString();
            List<String> variables = new ArrayList<>();
            route.get("variables").forEach(name -> variables.add(name.asString()));
            List<String> queries = new ArrayList<>();
            route.get("queries").forEach(name -> queries.add(name.asString()));
            List<String> properties = new ArrayList<>();
            route.get("properties").forEach(name -> properties.add(name.asString()));
            String where = entry.getKey() + " (" + key + ")";
            assertEquals(operation.pathVariables().size(), variables.size(), where + ": the path variables of the contract");
            assertEquals(new TreeSet<>(operation.queries().stream().map(query -> query.substring(0, query.indexOf(':'))).toList()), new TreeSet<>(queries),
                where + ": the query parameters of the contract");
            assertEquals(operation.properties().keySet(), new TreeSet<>(properties), where + ": the body properties of the contract");
            for (int at = 0; at < variables.size(); at++) {
                for (String name : "uuid".equals(operation.pathVariables().get(at).kind()) ? UUID_CLASSES : NUMBER_CLASSES) {
                    require(cases, failures, key + "_" + variables.get(at) + "_" + name);
                }
            }
            for (String query : operation.queries()) {
                String name = query.substring(0, query.indexOf(':'));
                for (String name2 : "number".equals(query.substring(query.indexOf(':') + 1)) ? QUERY_NUMBER_CLASSES : QUERY_TEXT_CLASSES) {
                    require(cases, failures, key + "_" + name + "_" + name2);
                }
            }
            for (var property : operation.properties().entrySet()) {
                for (String name : "number".equals(property.getValue()) ? NUMBER_PROPERTY_CLASSES : TEXT_PROPERTY_CLASSES) {
                    require(cases, failures, key + "_" + property.getKey() + "_" + name);
                }
            }
            if (!operation.properties().isEmpty()) {
                for (String name : BODY_CLASSES) {
                    require(cases, failures, key + "_" + name);
                }
                require(cases, failures, key + "_with_get");
                require(cases, failures, key + "_portal_with_a_malformed_body");
                require(cases, failures, key + "_portal_with_an_invalid_value");
            } else {
                require(cases, failures, key + "_with_post");
            }
            for (String name : ROUTE_CLASSES) {
                require(cases, failures, key + "_" + name);
            }
        }
        assertEquals(List.of(), failures);
    }

    private static void require(Set<String> cases, List<String> failures, String name) {
        if (!cases.contains(name)) {
            failures.add("the input catalog has no case " + name);
        }
    }
}
