package li.cil.oc.build;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.Remapper;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/** Relocates private libraries embedded in the OpenComputers jar. */
public final class RelocateEmbeddedJar {
    private static final String[][] RELOCATIONS = {
        {"scala", "li/cil/oc/internal/scalalib"},
        {"org/apache/commons/codec", "li/cil/oc/internal/commons/codec"},
        {"org/apache/commons/io", "li/cil/oc/internal/commons/io"}
    };

    private RelocateEmbeddedJar() {
    }

    public static void relocate(final Path jar) throws IOException {
        final Path temporaryJar = jar.resolveSibling(jar.getFileName() + ".relocating");

        try (InputStream input = Files.newInputStream(jar);
             ZipInputStream zipInput = new ZipInputStream(input);
             OutputStream output = Files.newOutputStream(temporaryJar);
             ZipOutputStream zipOutput = new ZipOutputStream(output)) {
            ZipEntry entry;
            while ((entry = zipInput.getNextEntry()) != null) {
                final String outputName = relocatePath(entry.getName());
                final ZipEntry outputEntry = new ZipEntry(outputName);
                outputEntry.setTime(entry.getTime());
                if (entry.getComment() != null) {
                    outputEntry.setComment(entry.getComment());
                }

                zipOutput.putNextEntry(outputEntry);
                if (!entry.isDirectory()) {
                    final byte[] contents = zipInput.readAllBytes();
                    zipOutput.write(isClassFile(entry.getName()) ? relocateClass(contents) : contents);
                }
                zipOutput.closeEntry();
            }
        } catch (final IOException | RuntimeException exception) {
            Files.deleteIfExists(temporaryJar);
            throw exception;
        }

        Files.move(temporaryJar, jar, StandardCopyOption.REPLACE_EXISTING);
    }

    private static String relocatePath(final String path) {
        return relocateInternalName(path);
    }

    private static boolean isClassFile(final String path) {
        return path.endsWith(".class");
    }

    private static byte[] relocateClass(final byte[] contents) {
        final ClassWriter writer = new ClassWriter(0);
        final ClassRemapper remapper = new ClassRemapper(writer, new Remapper() {
            @Override
            public String map(final String internalName) {
                return relocateInternalName(internalName);
            }

            @Override
            public Object mapValue(final Object value) {
                if (value instanceof String string) {
                    return relocateClassNameString(string);
                }
                return super.mapValue(value);
            }
        });
        new ClassReader(contents).accept(remapper, 0);
        return writer.toByteArray();
    }

    private static String relocateInternalName(final String name) {
        for (final String[] relocation : RELOCATIONS) {
            if (name.equals(relocation[0])) {
                return relocation[1];
            }
            if (name.startsWith(relocation[0] + "/")) {
                return relocation[1] + name.substring(relocation[0].length());
            }
        }
        return name;
    }

    private static String relocateClassNameString(final String value) {
        for (final String[] relocation : RELOCATIONS) {
            if (value.startsWith(relocation[0] + "/")) {
                return relocation[1] + value.substring(relocation[0].length());
            }
            final String source = relocation[0].replace('/', '.');
            if (value.startsWith(source + ".")) {
                return relocation[1].replace('/', '.') + value.substring(source.length());
            }
        }
        return value;
    }
}
