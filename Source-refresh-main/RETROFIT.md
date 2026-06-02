# Retrofit Automation — Refresh & Bulk Generate

This document describes the **retrofit automation** added to the DiffChecker
(`Source-refresh-main`) Spring Boot app: a web UI and backend that, after the
source comparison identifies which screens need retrofitting, run the two
Oracle **SilentODT** steps — **REFRESH** (RADXML upgrade) and **BULKGENERATION**
(artifact generation) — without leaving the browser.

---

## 1. The big picture

```
                ┌─────────────────────────────┐
   (existing)   │  /v1/source/form + /generate │   compare base (Oracle pointfix/kernel)
   DiffChecker  │  → source-diff-report.html   │   vs source (custom git) → matches
                └──────────────┬──────────────┘
                               │  result stored in HTTP session
                               ▼
                ┌─────────────────────────────┐
   (new)        │  /v1/retrofit/form           │   two cards: Refresh + Bulk Generate
   Retrofit     │  /v1/retrofit/refresh        │   build .txt lists + ODTOperations.properties
                │  /v1/retrofit/bulkgenerate   │   → run SilentODT → show console + log
                └─────────────────────────────┘
```

The comparison result is kept in the user's HTTP session, so the **Refresh**
step can be driven by the **EQUAL RADXML files** the comparison found — not by a
blind folder scan.

### End-to-end flow

1. **Compare** (`/v1/source/generate`) — finds matching/similar files. The result
   is stored in the session under the key `comparisonResults`.
2. The report page shows a **“Continue to Refresh & Bulk Generate →”** button.
3. **Refresh** (`/v1/retrofit/refresh`) — by default takes the **EQUAL** RADXML
   matches from the session, writes `srcFiles.txt` (custom) and `baseFiles.txt`
   (kernel) into the destination, generates `ODTOperations.properties` with a
   `REFRESH` operation, and runs SilentODT. Refreshed `*_RAD_CUSTOM` files land in
   the destination’s `RADXML` folder.
4. **Bulk Generate** (`/v1/retrofit/bulkgenerate`) — points at the refreshed
   RADXML folder (auto-built into `radxmlList.txt`), generates
   `ODTOperations.properties` with a `BULKGENERATION` operation, and runs
   SilentODT. INC / JS / SPC / SQL / UIXML / … are written to the destination.

---

## 2. Configuration (`application.properties`)

These are **machine-specific** — point them at the local SilentUtility install:

| Property | Meaning |
|----------|---------|
| `silentodt.home` | Folder containing `lib/`, `resource/`, `silentodt.bat`. Default: the in-repo `TOOLS/ODT/SOURCE/Consol/SilentUtility`. |
| `silentodt.java-home` | JDK/JRE **1.8** used to run the tool (it bundles `ojdbc6.jar`, so it should run under Java 8, not the app's Java 21). Blank → use the app's own JVM. The `JAVA_HOME` inside `resource/SilentOdt.properties` is **not** used by this integration. |
| `silentodt.timeout-seconds` | Max seconds to wait for a run before killing it. Default 1800. |

---

## 3. Class-by-class reference

All new code lives under `al.facilization.diffchecker.retrofit`.

### Controller

**`retrofit/RetrofitController.java`** — the web entry points.
- `GET /v1/retrofit/form` — renders the two-card form. Reads the comparison
  result from the session and passes the count of EQUAL RADXML files to the view.
- `POST /v1/retrofit/refresh` — if “use comparison result” is ticked, pulls the
  matches from the session and calls `runRefreshFromComparison`; otherwise calls
  the manual `runRefresh`. Shows a friendly error if no comparison is in session.
- `POST /v1/retrofit/bulkgenerate` — calls `runBulkGenerate`.
- Helpers `comparisonFromSession()` / `countEqualRadxml()` read the session
  attribute (`SourceDeltaController.COMPARISON_RESULTS`) safely.

### Configuration

**`retrofit/config/SilentOdtConfig.java`** — `@ConfigurationProperties("silentodt")`
holder for `home`, `javaHome`, `mainClass`
(`com.ofss.tools.odt.silent.SilentOdt`), `encryptClass`
(`com.ofss.tools.odt.silent.SilentODTEncryptDecrypt`) and `timeoutSeconds`.

### Services

**`retrofit/service/RetrofitService.java`** — the orchestrator. One public method
per scenario:
- `runRefresh(form)` — manual mode: source/base from folders or list files.
- `runRefreshFromComparison(form, comparison)` — **comparison-driven mode**:
  collects the EQUAL RADXML pairs, writes `srcFiles.txt`/`baseFiles.txt`, refreshes.
- `runBulkGenerate(form)` — generation step (RADXML folder / list / source path).
- Private `collectEqualRadxml(...)` — walks the comparison result and gathers the
  **distinct** source (custom) and base (kernel) **absolute paths** of every match
  whose `status == EQUAL` and whose file ends in `.xml`. This is what enforces
  “only the EQUAL RADXML files get refreshed.”
- Private `executeRefresh(...)`, `execute(...)` — build the operation block, write
  `ODTOperations.properties`, run the tool, and collect the console output, a tail
  of the SilentODT log file, and the list of files in the destination.

**`retrofit/service/OdtPropertiesService.java`** — all file I/O against the
SilentODT install:
- `writeXmlFileList(folder, listFile)` — recursively lists `*.xml` into a `.txt`
  (the Java equivalent of `GenerateFileList.bat`).
- `patchSilentOdtProperties(updates)` — patches individual `key=value` lines in
  `SilentOdt.properties` in place, preserving comments and ordering.
- `readOperationValue(key)` / `currentSymmetricKey()` — read existing values so the
  LOGIN block and symmetric key can be inherited.
- `writeOperations(...)` — regenerates `ODTOperations.properties` with `LOGIN`,
  `SETRELEASE` and the supplied `REFRESH`/`BULKGENERATION` block.
- `winPath(raw)` — converts a path to the doubled-backslash form
  (`C:\\Users\\…`) that `java.util.Properties` reads back correctly on Windows.

**`retrofit/service/SilentOdtRunner.java`** — the process launcher.
- `runSilentOdt()` — runs `com.ofss.tools.odt.silent.SilentOdt` directly via
  `java -cp "<home>/lib/*[;tools.jar]"` with the working directory set to
  `silentodt.home`. It deliberately **bypasses `silentodt.bat`**, which derives
  `JAVA_HOME` from a possibly-stale property and breaks on JRE-only installs.
- `encrypt(symKey, dbPass, dbUrl, loginPass)` — runs the bundled
  `SilentODTEncryptDecrypt` and parses its output lines
  (`Encrypted DB Password Value:…`, etc.) so plaintext passwords entered in the
  form are turned into ciphertext.
- `classpath()` — builds the `lib/*` classpath **as a string** (the `*` wildcard
  cannot go through `Path.resolve`, which throws `InvalidPathException` on Windows).
- Inner records `Encrypted` and `ProcessResult` carry the results.

### DTOs

| Class | Purpose |
|-------|---------|
| `retrofit/dto/RefreshForm.java` | Inputs for REFRESH: `fromComparison` flag, `refreshType`, src/base folders **or** list files, `srcRelType`/`baseRelType`, `destPath`, and a `CredentialOverride`. |
| `retrofit/dto/BulkGenerateForm.java` | Inputs for BULKGENERATION: RADXML folder / list file / source path, `fileType`, `gen` (artifacts), `destPath`, credentials. Holds the default artifact list. |
| `retrofit/dto/CredentialOverride.java` | Optional per-run RADTOOL/DB credentials and release codes. Blank fields = reuse what's already configured. Plaintext passwords here are encrypted on the fly. |
| `retrofit/dto/SilentOdtRunResult.java` | Result shown on the result page: operation, success/exit code, sanitised command, console output, log tail, files in destination, notes, error. |

### Changes to existing comparison code

- **`dto/SourceDeltaDetail.java`** — added `baseAbsolute` and `sourceAbsolute`
  (full paths **with extension**). The original `baseFile`/`sourceFile` strip the
  extension for display, so they can't rebuild a real `.xml` path — the absolute
  fields are what the refresh lists are built from. A 3-arg constructor is kept for
  backwards compatibility.
- **`util/SourceDeltaEngine.java`** — now records the absolute source/base paths on
  every match it creates.
- **`controller/SourceDeltaController.java`** — `generateReport` stores the result
  list in the session (`COMPARISON_RESULTS`) so the retrofit step can consume it.

### Templates

- **`templates/retrofit-form.html`** — two cards (Refresh, Bulk Generate), each with
  a collapsible “Advanced: credentials & release” section. The Refresh card has the
  **“Use EQUAL RADXML files from last comparison”** checkbox and shows how many EQUAL
  RADXML files are available.
- **`templates/retrofit-result.html`** — status banner, run details, console output,
  SilentODT log tail, and the list of files produced in the destination.
- **`templates/source-diff-report.html`** — added the “Continue to Refresh & Bulk
  Generate →” button linking the two stages.

---

## 4. Credential handling (security)

- Credential fields are **optional**. Left blank, the run reuses the already-encrypted
  values in `SilentOdt.properties` and the LOGIN block of `ODTOperations.properties`.
- Any plaintext password typed into the form is encrypted on the fly via the bundled
  `SilentODTEncryptDecrypt`; **only ciphertext is written to disk, and nothing
  sensitive is logged.**
- **Outstanding security debt:** `SilentOdt.properties` commits the symmetric key
  (`oraclefinancials`) in plaintext next to the encrypted DB password/URL, which makes
  the ciphertext effectively reversible. Rotate the DB/RADTOOL credentials if this
  points at production or any environment with unmasked data, and keep the symmetric
  key out of version control.

---

## 5. Notes & known limitations

- **JDK 8 for the tool.** SilentODT is a Java 1.8-era tool. Set `silentodt.java-home`
  to a JDK 8 even though the Spring app itself runs on Java 21.
- **`lib/` jars required.** The tool only runs where `lib/SilentUtility.jar` +
  `lib/ojdbc6.jar` exist. The in-repo copy now includes them.
- **Build fix.** `pom.xml` had a stray `2` after `</groupId>` that broke every Maven
  build; it was removed. Build with IntelliJ's bundled Maven (the repo's `mvnw` is
  missing its `.mvn/wrapper` files) and online (deps come from the internal Nexus).
- **Bulk Generate scope.** Because Bulk Generate scans the **refresh output** folder,
  it is naturally limited to the screens that were refreshed (i.e. the EQUAL set).
- The later doc steps (spool SQL, EAR class deployment to WebLogic) are **not**
  automated by this feature.

---

## 6. Quick start

1. Set `silentodt.home` and `silentodt.java-home` in `application.properties`.
2. Run the app: `mvn -DskipTests spring-boot:run` → http://localhost:8080
3. `/v1/source/form` → run a comparison that includes the **RADXML** directory.
4. On the report, click **Continue to Refresh & Bulk Generate**.
5. **Refresh**: keep “Use EQUAL RADXML files from last comparison” ticked, set the
   destination, **Run Refresh**.
6. **Bulk Generate**: point the RADXML folder at `<refresh dest>\RADXML`, set the
   destination, **Run Bulk Generate**.
