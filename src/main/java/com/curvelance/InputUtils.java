package com.curvelance;

import com.curvelance.util.TriConsumer;
import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;

import java.io.FileInputStream;
import java.io.InputStream;
import java.net.URL;
import java.util.function.BiConsumer;

public class InputUtils {
    /**
     * Reads first encounted array with the
     * jsonPath is path separated by '/'
     */
    public static void readJsonArrayKv(String file, String jsonPath, TriConsumer<String, String, String> consumer) {
        JsonFactory factory = new JsonFactory();
        boolean arrayStarted = false;
        boolean arrayElementStarted = false;
        try (InputStream is = loadFile(file); JsonParser parser = factory.createParser(is)) {
            JsonToken token = parser.nextToken();
            if (token != JsonToken.START_OBJECT) {
                return;
            }

            while (true) {
                token = parser.nextToken();
                if (token != JsonToken.FIELD_NAME) {
                    break;
                }
                String domain = parser.getValueAsString();

                token = parser.nextToken();
                if (token != JsonToken.START_ARRAY) {
                    break;
                }

                while (true) {
                    token = parser.nextToken();
                    if (token != JsonToken.START_ARRAY) {
                        break;
                    }

                    String val1;
                    String val2;

                    token = parser.nextToken();
                    if (token != JsonToken.VALUE_STRING) {
                        break;
                    }
                    val1 = parser.getValueAsString();

                    token = parser.nextToken();
                    if (token != JsonToken.VALUE_STRING) {
                        break;
                    }
                    val2 = parser.getValueAsString();

                    consumer.accept(domain, val1, val2);

                    token = parser.nextToken();
                    if (token != JsonToken.END_ARRAY) {
                        break;
                    }
                }
            }
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    public static InputStream loadFile(String file) {
        URL resource = InputUtils.class.getResource(file);

        try {
            if (resource != null) {
                return resource.openStream();
            }
            return new FileInputStream(file);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
