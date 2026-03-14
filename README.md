# XProperties

**XProperties** is a human-friendly configuration format and Java library that extends the classic `.properties` file format with placeholders, directives, environment variable import, and built-in secret management via RSA encryption.

- **File extension:** `.xprop`
- **Encrypted file extension:** `.xprop.enc`
- **Java package:** `jawaf.util.xproperties`
- **Requires:** Java 17+, Maven 3.8+

---

## Table of contents

1. [Format overview](#1-format-overview)
2. [Key = value syntax](#2-key--value-syntax)
3. [Comments](#3-comments)
4. [Placeholders](#4-placeholders)
5. [Directives](#5-directives)
   - [@import](#import)
   - [@env](#env)
   - [@secretKey](#secretkey)
   - [@encrypt](#encrypt)
   - [@remove](#remove)
   - [@generateKeys](#generatekeys)
6. [Execution order](#6-execution-order)
7. [Secret management — full lifecycle](#7-secret-management--full-lifecycle)
8. [Java API](#8-java-api)
   - [Loading a file](#loading-a-file)
   - [Reading values](#reading-values)
   - [Typed getters](#typed-getters)
   - [Subsets](#subsets)
   - [Resolution modes](#resolution-modes)
9. [Package structure](#9-package-structure)
10. [Exception hierarchy](#10-exception-hierarchy)
11. [Building](#11-building)
12. [Complete example](#12-complete-example)

---

## 1. Format overview

```xprop
# This is a comment
app.name    = MyApp
app.version = 2.1.0
app.port    = ${env.PORT : 8080}

base.url  = https://api.myapp.com
api.users = ${base.url}/v1/users

"Nome Completo" = Mario Rossi
link = "http://example.com?x=y&z=1"

@env(prefix="env.", vars="PORT,NODE_ENV")
@import(file="./config/database.xprop", prefix="db.")
@secretKey(env="APP_MASTER_KEY")
@import(file="secrets.xprop.enc", encrypted="true", prefix="secret.")
```

---

## 2. Key = value syntax

The separator between key and value is the **first `=`** on the line. Both key and value are **trimmed** automatically.

```xprop
# Simple entries
host    = localhost
port    = 5432
debug   = true
timeout = 30.5
path    = /usr/local/bin

# Value with spaces — no quotes needed
address = Via Roma 12, Milano

# Key with spaces — quotes required
"Full Name" = Mario Rossi

# Value with = — quotes required
link = "http://example.com?x=y&z=1"

# Both key and value with special characters
"Default Query" = "SELECT * FROM t WHERE id=1"
```

**Quoting rules:**

| Condition | Quotes required |
|-----------|:-:|
| Key contains spaces or `=` | ✅ |
| Value contains `=` | ✅ |
| All other cases | ❌ (accepted silently if present) |

**Type inference** — values are stored as strings but typed getters parse them on demand:

| Raw value | Inferred type |
|-----------|--------------|
| `5432` | `int` |
| `3.14` | `double` |
| `true`, `yes`, `1` | `boolean` true |
| `false`, `no`, `0` | `boolean` false |
| everything else | `String` |

**Multi-line values** — use a trailing `\` to continue on the next line:

```xprop
message = Welcome to \
          our application
# result: "Welcome to our application"
```

**Last definition wins** — if a key is defined more than once, the last value is used.

---

## 3. Comments

`#` is the only comment character. Block comments are not supported.

```xprop
# Full-line comment

host = localhost  # inline comment after a value

color = #FF0000   # hash with no space before it → part of the value, NOT a comment
```

**Inline comment rules:**
- A `#` preceded by **at least one space** starts a comment.
- A `#` directly attached to the value (no space before it) is treated as part of the value.
- A `#` inside a **double-quoted string** is always preserved.

```xprop
tag    = #important        # → value is "#important"
label  = "hello # world"   # → value is "hello # world"
note   = hello # world     # → value is "hello"
```

---

## 4. Placeholders

Placeholders allow values to reference other keys, resolved at load time.

```xprop
${key}
${key : default value}
```

**Simple reference:**
```xprop
host = localhost
port = 5432
url  = jdbc:postgresql://${host}:${port}/mydb
# → jdbc:postgresql://localhost:5432/mydb
```

**Chained references** (resolved recursively):
```xprop
a = x
b = ${a}y
c = ${b}z
# c → xyz
```

**Default value** — used when the key is absent or its resolved value is blank:
```xprop
timeout = ${custom.timeout : 30}
app.env = ${env.NODE_ENV : production}
```

**Keys with spaces** in placeholders:
```xprop
"Full Name" = Mario Rossi
greeting    = Hello ${Full Name}!
```

**Cycle detection** — a circular reference (`a → b → a`) throws `XPropResolutionException` at load time.

**Resolution modes:**

| Mode | Behaviour on unresolvable placeholder |
|------|--------------------------------------|
| `STRICT` (default) | Throws `XPropResolutionException` |
| `LENIENT` | Leaves the placeholder as-is (e.g. `${missing.key}`) |

---

## 5. Directives

All directives follow this syntax:

```xprop
@directiveName(param1="value1", param2="value2")
```

- Parameters are always **named** (`key="value"`).
- Parameter order is **irrelevant**.
- Quotes are **required** on parameter values.

---

### @import

Loads an external `.xprop` file (local or remote) and merges its entries into the current configuration.

```xprop
# From a local file, with prefix
@import(file="./config/database.xprop", prefix="db.")

# From a local file, no prefix
@import(file="./config/shared.xprop")

# From a remote URL, ignore if unreachable
@import(url="https://config.internal/flags.xprop", prefix="ff.", fallback="ignore")

# Encrypted file (requires @secretKey to be declared first)
@import(file="secrets.xprop.enc", encrypted="true", prefix="secret.")
```

| Parameter | Required | Default | Description |
|-----------|:--------:|---------|-------------|
| `file` | ❌ \* | — | Local file path (relative or absolute) |
| `url` | ❌ \* | — | Remote HTTP/HTTPS URL |
| `prefix` | ❌ | none | Prefix applied to all imported keys |
| `fallback` | ❌ | `"error"` | `"error"` = fail if unreachable; `"ignore"` = skip silently |
| `encrypted` | ❌ | `"false"` | If `"true"`, decrypts values using the key from `@secretKey` |

\* Exactly one of `file` or `url` must be present.

---

### @env

Imports system environment variables into the configuration.

```xprop
# All variables with prefix "env."
@env(prefix="env.")

# Only specific variables
@env(prefix="sys.", vars="PATH,HOME,USER")

# No prefix, all variables
@env()
```

| Parameter | Required | Default | Description |
|-----------|:--------:|---------|-------------|
| `prefix` | ❌ | none | Prefix applied to imported variable names |
| `vars` | ❌ | all | Comma-separated list of variable names to import |

---

### @secretKey

Declares the RSA private key used to decrypt values in encrypted files imported with `encrypted="true"`.

```xprop
# From a PEM file
@secretKey(file="./keys/app.priv")

# From an environment variable (Base64-encoded PKCS#8 key)
@secretKey(env="APP_MASTER_KEY")
```

| Parameter | Required | Description |
|-----------|:--------:|-------------|
| `file` | ❌ \* | Path to the private key PEM file |
| `env` | ❌ \* | Name of the environment variable containing the Base64-encoded key |

\* Exactly one of `file` or `env` must be present.

---

### @encrypt

Encrypts a plain key=value file and writes a `.xprop.enc` file. This directive is **idempotent**: it is silently skipped if the output file already exists or if the key file is not readable.

```xprop
@encrypt(file="secrets.properties", keyFile="./keys/app.pub")
@encrypt(file="secrets.properties", keyFile="./keys/app.pub", remove="true")
```

| Parameter | Required | Default | Description |
|-----------|:--------:|---------|-------------|
| `file` | ✅ | — | Plain source file to encrypt |
| `keyFile` | ✅ | — | RSA public key PEM file used to encrypt |
| `remove` | ❌ | `"false"` | If `"true"`, deletes `keyFile` after successful encryption |

**Behaviour when executed:**
1. Reads all key=value entries from `file`
2. Encrypts each value with hybrid RSA+AES-256-GCM
3. Writes `<filename>.xprop.enc`
4. Deletes the plain `file`
5. If `remove="true"` → also deletes `keyFile`

**Skipped silently when:**
- `<filename>.xprop.enc` already exists
- `keyFile` is missing or unreadable

---

### @remove

Deletes a file from the filesystem.

```xprop
@remove(file="./keys/app.pub")
```

| Parameter | Required | Description |
|-----------|:--------:|-------------|
| `file` | ✅ | Path of the file to delete |

If the file does not exist, a **warning is printed to the console** and execution continues normally.

---

### @generateKeys

Generates an RSA key pair and saves it as two PEM files.

```xprop
@generateKeys(filePath="./keys/app", size="4096")
@generateKeys(filePath="./keys/app", size="4096", overwrite="true")
```

| Parameter | Required | Default | Description |
|-----------|:--------:|---------|-------------|
| `filePath` | ✅ | — | Base path without extension |
| `size` | ✅ | — | RSA key size in bits (e.g. `2048`, `4096`) |
| `overwrite` | ❌ | `"false"` | If `"false"`, skipped silently when either file already exists |

Produces:
- `<filePath>.pub` — public key (X.509 PEM), used by `@encrypt`
- `<filePath>.priv` — private key (PKCS#8 PEM), used by `@secretKey`

---

## 6. Execution order

Regardless of where directives appear in the file, they are always executed in this fixed order:

```
1. @generateKeys   — generate RSA key pair if needed
2. @secretKey      — load the private key into the loading context
3. @env            — import environment variables
4. @encrypt        — encrypt plain file → .xprop.enc  (one-shot, idempotent)
5. @remove         — delete files explicitly
6. @import         — load external files / URLs
7. key=value       — inline entries merged (last definition wins)
8. ${...}          — all placeholders resolved
```

---

## 7. Secret management — full lifecycle

XProperties uses **hybrid encryption**: each value is encrypted with a fresh AES-256-GCM key, which is itself encrypted with the RSA public key. This allows arbitrarily long values without RSA block-size limits.

### First run — preparation

```xprop
# Step 1 — generate a key pair (skipped on subsequent runs)
@generateKeys(filePath="./keys/app", size="4096")

# Step 2 — encrypt the plain file and remove the public key
@encrypt(file="secrets.properties", keyFile="./keys/app.pub", remove="true")
```

After this run:
- `secrets.xprop.enc` has been created
- `secrets.properties` has been deleted
- `./keys/app.pub` has been deleted (because `remove="true"`)
- `./keys/app.priv` remains — **keep it secret**

### Every subsequent run — runtime

```xprop
# Load the private key (from file or environment variable)
@secretKey(file="./keys/app.priv")

# Import and decrypt
@import(file="secrets.xprop.enc", encrypted="true", prefix="secret.")
```

The `.xprop.enc` file already exists, so `@generateKeys` and `@encrypt` are silently skipped. The private key decrypts the values at load time — they are available in plaintext only in memory.

### Encrypted file format

The `.xprop.enc` file is a valid `.xprop` file where every value is an encrypted blob:

```
# XProperties encrypted file — do not edit values manually
# Generated by @encrypt directive

db.password = ENC:RSA-AES256GCM:<base64_rsa_encrypted_aes_key>:<base64_iv_and_ciphertext>
api.token   = ENC:RSA-AES256GCM:<base64_rsa_encrypted_aes_key>:<base64_iv_and_ciphertext>
```

---

## 8. Java API

### Loading a file

```java
// Simplest form — load from a Path
XProperties cfg = XProperties.load(Path.of("app.xprop"));

// With explicit builder (allows setting resolution mode)
XProperties cfg = XPropertiesBuilder.builder()
        .mode(ResolutionMode.LENIENT)
        .parse(Path.of("app.xprop"));

// From a classpath resource
XProperties cfg = XPropertiesBuilder.builder()
        .parse(MyApp.class.getResourceAsStream("/app.xprop"));

// From a raw string (useful for tests)
XProperties cfg = XProperties.of("""
        host = localhost
        port = 5432
        url  = jdbc:postgresql://${host}:${port}/mydb
        """);
```

### Reading values

```java
// Required — throws NoSuchElementException if absent
String host = cfg.get("db.host");

// With default value
String host = cfg.get("db.host", "localhost");

// Optional
Optional<String> host = cfg.getOptional("db.host");

// Check presence
boolean exists = cfg.contains("db.host");

// All entries as a Map
Map<String, String> all = cfg.asMap();
```

### Typed getters

```java
int     port    = cfg.getInt("db.port");
int     port    = cfg.getInt("db.port", 5432);      // with default
long    maxSize = cfg.getLong("cache.max");
double  ratio   = cfg.getDouble("app.ratio");
boolean debug   = cfg.getBoolean("app.debug");
boolean debug   = cfg.getBoolean("app.debug", false);
```

`getBoolean` recognises (case-insensitive): `true`, `yes`, `1` → `true`; everything else → `false`.

### Subsets

```java
// Returns a new XProperties with only keys starting with "db.",
// with the prefix stripped from the returned keys
XProperties db = cfg.subset("db.");

String host = db.get("host");  // equivalent to cfg.get("db.host")
int    port = db.getInt("port");
```

### Resolution modes

```java
// STRICT (default) — throws XPropResolutionException on unresolvable placeholders
XProperties cfg = XPropertiesBuilder.builder()
        .mode(ResolutionMode.STRICT)
        .parseString("url = ${missing.key}");  // throws

// LENIENT — leaves unresolvable placeholders as-is
XProperties cfg = XPropertiesBuilder.builder()
        .mode(ResolutionMode.LENIENT)
        .parseString("url = ${missing.key}");

cfg.get("url");  // → "${missing.key}"
```

---

## 9. Package structure

```
jawaf.util.xproperties
│
├── XProperties               Public API — immutable resolved configuration
├── XPropertiesBuilder        Fluent builder and entry point
│
├── model/
│   ├── Token                 Lexer output unit (record)
│   └── ResolutionMode        STRICT / LENIENT enum
│
├── exception/
│   ├── XPropException        Base exception (RuntimeException)
│   ├── XPropParseException   Syntax error (carries line number)
│   ├── XPropResolutionException  Placeholder cycle or unknown key
│   ├── XPropDirectiveException   Invalid directive parameters or I/O failure
│   └── XPropCryptoException  Encryption / decryption failure
│
├── crypto/
│   ├── CryptoService         Hybrid RSA+AES-256-GCM encrypt/decrypt
│   ├── KeyPairManager        RSA key pair generation and PEM file I/O
│   └── EncFileWriter         Writes .xprop.enc from a plain key=value map
│
├── parser/
│   ├── Lexer                 Tokenises raw lines into Token list
│   ├── DirectiveParser       Parses @name(k="v", ...) into DirectiveCall
│   ├── PlaceholderResolver   Expands ${...} with cycle detection
│   ├── RemoteLoader          Fetches .xprop content from HTTP/HTTPS URLs
│   └── XPropertiesParser     Orchestrator — runs all phases in order
│
└── directive/
    ├── Directive             Interface — execute(LoadingContext)
    ├── LoadingContext        Mutable state shared across directives
    ├── DirectiveFactory      Maps directive names to implementations
    ├── GenerateKeysDirective @generateKeys
    ├── SecretKeyDirective    @secretKey
    ├── EnvDirective          @env
    ├── EncryptDirective      @encrypt
    ├── ImportDirective       @import
    └── RemoveDirective       @remove
```

---

## 10. Exception hierarchy

```
XPropException  (RuntimeException)
├── XPropParseException          syntax error — getLine() returns 1-based line number
├── XPropResolutionException     circular reference or unknown key (STRICT mode)
├── XPropDirectiveException      bad directive parameters or I/O failure
└── XPropCryptoException         RSA/AES encryption or decryption failure
```

All exceptions are unchecked. `XPropParseException` exposes `getLine()` for precise error reporting.

---

## 11. Building

```bash
# Compile and run all tests
mvn test

# Package as JAR
mvn package

# Skip tests
mvn package -DskipTests
```

**Dependencies** (all in `pom.xml`):
- JUnit Jupiter 5.10.2 (test scope only)
- No runtime dependencies — uses only the Java standard library (JCA, `java.net.http`)

---

## 12. Complete example

### File structure

```
myapp/
├── app.xprop
├── config/
│   └── database.xprop
├── keys/
│   └── app.priv          # keep secret — never commit
└── secrets.xprop.enc     # safe to commit
```

### `config/database.xprop`

```xprop
# Database connection settings
host = db.example.com
port = 5432
name = mydb
pool.size = 10
```

### `app.xprop`

```xprop
# ── Key management ─────────────────────────────────────────────────────
# Generate key pair on first run (skipped if files already exist)
@generateKeys(filePath="./keys/app", size="4096")

# Encrypt plain secrets on first run (skipped if .xprop.enc already exists)
@encrypt(file="secrets.properties", keyFile="./keys/app.pub", remove="true")

# ── Runtime ─────────────────────────────────────────────────────────────
@secretKey(file="./keys/app.priv")
@env(prefix="env.", vars="PORT,NODE_ENV,HOME")
@import(file="./config/database.xprop", prefix="db.")
@import(file="secrets.xprop.enc",       encrypted="true", prefix="secret.")
@import(url="https://cfg.internal/flags.xprop", prefix="ff.", fallback="ignore")

# ── Application ──────────────────────────────────────────────────────────
app.name    = MyApp
app.version = 2.1.0
app.env     = ${env.NODE_ENV : production}
app.port    = ${env.PORT : 8080}

# ── Composed values ───────────────────────────────────────────────────────
base.url   = https://api.myapp.com
api.health = ${base.url}/health
api.users  = ${base.url}/v1/users

db.url = jdbc:postgresql://${db.host}:${db.port}/${db.name}

# ── Keys with spaces ──────────────────────────────────────────────────────
"App Display Name" = MyApp Platform
welcome.message    = Welcome to ${App Display Name}!
```

### Java usage

```java
import jawaf.util.xproperties.XProperties;
import jawaf.util.xproperties.XPropertiesBuilder;
import jawaf.util.xproperties.model.ResolutionMode;

// Load
XProperties cfg = XProperties.load(Path.of("app.xprop"));

// Application config
String  appName = cfg.get("app.name");             // "MyApp"
int     port    = cfg.getInt("app.port");           // 8080 (or from env PORT)
boolean debug   = cfg.getBoolean("app.debug", false);

// Database subset
XProperties db = cfg.subset("db.");
String dbUrl   = db.get("url");                    // full JDBC URL
int    poolSz  = db.getInt("pool.size");           // 10

// Secrets (decrypted at load time, plaintext only in memory)
String dbPass  = cfg.get("secret.db.password");
String apiKey  = cfg.get("secret.api.token");

// Feature flags (lenient — may be absent if URL was unreachable)
XProperties flags = XPropertiesBuilder.builder()
        .mode(ResolutionMode.LENIENT)
        .parse(Path.of("app.xprop"));
boolean newUi = flags.getBoolean("ff.new-ui", false);
```
