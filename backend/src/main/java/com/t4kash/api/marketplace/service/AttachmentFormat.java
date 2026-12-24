package com.t4kash.api.marketplace.service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Formatos que se aceptan como adjunto y como reconocerlos por su contenido.
 *
 * <p>La extension y el tipo MIME los escribe quien sube el archivo: un ejecutable o una pagina
 * HTML pueden llamarse {@code carnet.pdf}. Los primeros bytes no se falsean sin que el archivo
 * deje de abrir como lo que dice ser.
 */
enum AttachmentFormat {
    PDF("application/pdf", List.of("pdf")) {
        @Override
        boolean matches(byte[] content) {
            // Los lectores aceptan basura antes de la cabecera, pero aqui se exige al inicio:
            // asi un archivo no puede ser a la vez un PDF y otra cosa.
            return startsWith(content, "255044462D");
        }
    },
    PNG("image/png", List.of("png")) {
        @Override
        boolean matches(byte[] content) {
            return startsWith(content, "89504E470D0A1A0A");
        }
    },
    JPEG("image/jpeg", List.of("jpg", "jpeg"), "image/jpg", "image/pjpeg") {
        @Override
        boolean matches(byte[] content) {
            return startsWith(content, "FFD8FF");
        }
    },
    WEBP("image/webp", List.of("webp")) {
        @Override
        boolean matches(byte[] content) {
            return startsWith(content, "52494646")
                    && content.length >= 12
                    && "WEBP".equals(new String(content, 8, 4, StandardCharsets.US_ASCII));
        }
    },
    TEXT("text/plain", List.of("txt")) {
        @Override
        boolean matches(byte[] content) {
            return isText(content);
        }
    },
    DOC("application/msword", List.of("doc")) {
        @Override
        boolean matches(byte[] content) {
            return startsWith(content, "D0CF11E0A1B11AE1");
        }
    },
    DOCX(
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            List.of("docx")
    ) {
        @Override
        boolean matches(byte[] content) {
            return startsWith(content, "504B0304") && hasZipEntry(content, "word/document.xml");
        }
    },
    ZIP("application/zip", List.of("zip"), "application/x-zip-compressed", "application/x-zip") {
        @Override
        boolean matches(byte[] content) {
            // El segundo es un ZIP vacio.
            return startsWith(content, "504B0304") || startsWith(content, "504B0506");
        }
    };

    private static final String UNKNOWN_MIME = "application/octet-stream";
    /** Un documento normal trae decenas de entradas; el tope evita recorrer un ZIP malicioso. */
    private static final int MAX_ZIP_ENTRIES = 200;
    private static final long MAX_UNZIPPED_BYTES = 50L * 1024L * 1024L;

    private final String mimeType;
    private final List<String> extensions;
    private final Set<String> otherMimeTypes;

    AttachmentFormat(String mimeType, List<String> extensions, String... otherMimeTypes) {
        this.mimeType = mimeType;
        this.extensions = extensions;
        this.otherMimeTypes = Set.of(otherMimeTypes);
    }

    abstract boolean matches(byte[] content);

    String mimeType() {
        return mimeType;
    }

    static Optional<AttachmentFormat> ofExtension(String extension) {
        return Arrays.stream(values())
                .filter(format -> format.extensions.contains(extension))
                .findFirst();
    }

    /** Android manda application/octet-stream o nada cuando no reconoce el archivo. */
    boolean declaredAs(String contentType) {
        String declared = contentType == null
                ? ""
                : contentType.split(";", 2)[0].trim().toLowerCase(Locale.ROOT);
        return declared.isEmpty()
                || UNKNOWN_MIME.equals(declared)
                || mimeType.equals(declared)
                || otherMimeTypes.contains(declared);
    }

    private static boolean startsWith(byte[] content, String hexSignature) {
        byte[] signature = HexFormat.of().parseHex(hexSignature);
        return content.length >= signature.length
                && Arrays.equals(content, 0, signature.length, signature, 0, signature.length);
    }

    /** Un TXT no tiene firma: se acepta si es texto legible y no empieza como otro formato. */
    private static boolean isText(byte[] content) {
        if (startsWith(content, "FFFE") || startsWith(content, "FEFF")) {
            return true;
        }
        if (startsWith(content, "255044462D")) {
            return false;
        }
        for (byte value : content) {
            if (value >= 0 && value < 0x20 && value != '\t' && value != '\n' && value != '\r' && value != '\f') {
                return false;
            }
        }
        // El Bloc de notas viejo guarda en Windows-1252: sin bytes de control sigue siendo texto,
        // pero un binario corto podria colarse, asi que se exige que la mayoria sea ASCII.
        return isUtf8(content) || asciiShare(content) >= 0.7;
    }

    private static boolean isUtf8(byte[] content) {
        try {
            StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(content));
            return true;
        } catch (CharacterCodingException exception) {
            return false;
        }
    }

    private static double asciiShare(byte[] content) {
        int ascii = 0;
        for (byte value : content) {
            if (value >= 0) {
                ascii++;
            }
        }
        return (double) ascii / content.length;
    }

    private static boolean hasZipEntry(byte[] content, String name) {
        byte[] buffer = new byte[8192];
        long unzipped = 0;
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(content))) {
            for (int index = 0; index < MAX_ZIP_ENTRIES; index++) {
                ZipEntry entry = zip.getNextEntry();
                if (entry == null) {
                    return false;
                }
                if (name.equals(entry.getName())) {
                    return true;
                }
                int read;
                while ((read = zip.read(buffer)) > 0) {
                    unzipped += read;
                    if (unzipped > MAX_UNZIPPED_BYTES) {
                        return false;
                    }
                }
            }
            return false;
        } catch (IOException | IllegalArgumentException exception) {
            return false;
        }
    }
}
