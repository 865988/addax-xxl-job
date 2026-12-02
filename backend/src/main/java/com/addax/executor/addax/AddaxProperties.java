package com.addax.executor.addax;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "addax")
public class AddaxProperties {
    private String home = "/opt/addax";
    private String binScript = "";
    private String tempDir = "./logs/addax/tmp";
    private String logDir = "./logs/addax";
    private String defaultJvmParam = "-Xms1G -Xmx2G";
    private int defaultTimeoutMinutes = 60;
    private boolean mockWhenMissing = false;
}
