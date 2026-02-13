```markdown
# Source Delta DiffChecker

A Spring Boot service designed to compare source directories and generate JSON responses highlighting matching or similar files between a base patch directory and a base directory.

---

## Features

- Compare multiple directories for matching source files.
- Supports three comparison types:
    - `EQUAL`: Exact file name matches.
    - `SIMILAR`: Partial file name matches.
    - `ALL`: Both exact and similar matches.
- Returns comparison results as JSON.
- Logs directory comparison results and errors.

---

## API Endpoints

### 1. POST `/v1/source/json`

**Description:**  
Compare directories and return results as JSON.

**Request Body:**  
An array of `SourceDeltaRequest` objects.

```json
[
  {
    "basePath": "C:\\path\\to\\base",
    "sourcePath": "C:\\path\\to\\source",
    "directories": ["SPC", "TRG", "RADXML"],
    "comparisonType": "ALL"
  }
]
```

**Response:**  
A list of `SourceDeltaResponse` objects describing matches per directory.

---

### 2. GET `/v1/source/form` (http://localhost:8080/v1/source/form)

**Description:**  
Displays a form for submitting directory comparison requests.

---

### 3. POST `/v1/source/generate` (http://localhost:8080/v1/source/generate)

**Description:**  
Generates a grouped JSON response based on the provided form data.

**Request Body:**  
A `SourceDeltaFormWrapper` object containing multiple `SourceDeltaRequest` objects.

**Response:**  
Grouped JSON results of matching files.

---

## Data Transfer Objects \(DTOs\)

### `SourceDeltaRequest`

- `basePath` \(String\): Path to the base patch directory.
- `sourcePath` \(String\): Path to the source directory.
- `directories` \(String\[\]\): List of subdirectories to compare.
- `comparisonType` \(Enum\): One of `EQUAL`, `SIMILAR`, or `ALL`.

### `SourceDeltaResponse`

- `basePath` \(String\): Path to the base patch directory.
- `sourcePath` \(String\): Path to the source directory.
- `directory` \(String\): The current subdirectory compared.
- `comparisonType` \(Enum\): Type of comparison performed.
- `changes` \(int\): Number of matches found.
- `matches` \(List\<SourceDeltaDetail\>\): Detailed list of matched files.

### `SourceDeltaDetail`

- `baseFile` \(String\): Relative path of the file in the base directory.
- `sourceFile` \(String\): Relative path of the file in the source directory.
- `status` \(String\): Match status \(`EQUAL` or `SIMILAR`\).

---

## Logging

- Logs the number of matches per directory.
- Logs errors if directories or files cannot be read.

---

## Project Structure

- `SourceDeltaController` — REST controller with endpoints for JSON results and form handling.
- `SourceDeltaService` — Core logic for directory comparison and matching.
- `SourceDeltaEngine` — Implements the file comparison logic.
- `SourceDeltaUtil` — Utility class for filename extraction and other helpers.

---

## File Comparison Logic

- Uses Java NIO to list files in both source and base directories.
- Compares filenames based on the requested comparison type.
- Collects matched files into response DTOs.

---

## Usage Notes

- Paths must be accessible by the running application.
- Directories that do not exist or fail to read are logged as errors but do not break the entire process.

---

## Running the Service

- Requires Java 17+ and Spring Boot.
- Build and run with Maven or your preferred Spring Boot tooling.
- Access REST endpoints via HTTP POST and GET requests.

---

## Installation

1. Clone the repository:
   ```bash
   git clone https://github.com/your-username/source-delta-diffchecker.git
   ```

2. Navigate to the project directory:
   ```bash
   cd source-delta-diffchecker
   ```

3. Build the project using Maven:
   ```bash
   mvn clean install
   ```

4. Run the application:
   ```bash
   mvn spring-boot:run
   ```

---

## Testing

- Unit tests are included for core functionality.
- Run tests using Maven:
  ```bash
  mvn test
  ```

---
