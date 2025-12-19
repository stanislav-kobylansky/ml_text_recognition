package com.curvelance.model;

import java.io.FileOutputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

public class SvmLightWriter implements AutoCloseable {
    private final OutputStream out;

    public SvmLightWriter(String name) {
        try {
            this.out = new FileOutputStream(name);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    public void write(String label, List<String> features) {
        try {
            StringBuilder sb = new StringBuilder();
            sb.append(label).append(" ");
            features.forEach(val -> sb.append(val).append(":1 "));
            sb.append("#\n");
            out.write(sb.toString().getBytes(StandardCharsets.US_ASCII));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    public void close() throws Exception {
        out.close();
    }
}
