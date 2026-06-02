package al.facilization.diffchecker.retrofit.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Location of the Oracle SilentODT (Developer Workbench) installation and the
 * JDK used to run it. These are machine-specific and configured in
 * application.properties under the {@code silentodt.*} prefix.
 */
@Data
@Component
@ConfigurationProperties(prefix = "silentodt")
public class SilentOdtConfig {

    /** Absolute path to the SilentUtility folder (the one containing lib/, resource/, silentodt.bat). */
    private String home;

    /** JAVA_HOME used to launch the tool. If blank, the JVM's own java is used. Must be a JDK/JRE 1.8 for this tool. */
    private String javaHome;

    /** Fully qualified main class of the silent runner. */
    private String mainClass = "com.ofss.tools.odt.silent.SilentOdt";

    /** Fully qualified main class of the credential encryptor. */
    private String encryptClass = "com.ofss.tools.odt.silent.SilentODTEncryptDecrypt";

    /** Max seconds to wait for a SilentODT run before giving up. */
    private long timeoutSeconds = 1800;
}
