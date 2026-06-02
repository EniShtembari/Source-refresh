package al.facilization.diffchecker.retrofit.dto;

import lombok.Data;
import org.springframework.util.StringUtils;

/**
 * Optional, per-run credential / release overrides. Any blank field means
 * "keep whatever is already configured in SilentOdt.properties /
 * ODTOperations.properties". Plaintext passwords supplied here are encrypted
 * on the fly with the bundled SilentODTEncryptDecrypt and never persisted as
 * plaintext.
 */
@Data
public class CredentialOverride {

    // --- RADTOOL (ODT login) ---
    private String radtoolUser;
    private String radtoolPassword;      // plaintext, will be encrypted

    // --- FLEXCUBE / ODT schema (DB) ---
    private String dbUser;
    private String dbPassword;           // plaintext, will be encrypted
    private String jdbcUrl;              // plaintext, will be encrypted
    private String symmetricKey;         // used as the encryption key; defaults to existing one

    // --- Release / environment (SETRELEASE) ---
    private String relCode;
    private String envCode;
    private String langCode;

    public boolean hasDbPassword()  { return StringUtils.hasText(dbPassword); }
    public boolean hasJdbcUrl()     { return StringUtils.hasText(jdbcUrl); }
    public boolean hasRadtoolPass() { return StringUtils.hasText(radtoolPassword); }

    /** True when any field that requires running the encryptor was supplied. */
    public boolean needsEncryption() {
        return hasDbPassword() || hasJdbcUrl() || hasRadtoolPass();
    }
}
