package com.t4kash.api.marketplace.service;

import com.t4kash.api.exception.ForbiddenOperationException;
import com.t4kash.api.marketplace.dto.AttachmentResponse;
import com.t4kash.api.marketplace.entity.ArchivoAdjunto;
import com.t4kash.api.marketplace.entity.Tarea;
import com.t4kash.api.marketplace.repository.ArchivoAdjuntoRepository;
import com.t4kash.api.marketplace.repository.EntregaRepository;
import com.t4kash.api.marketplace.repository.TareaRepository;
import com.t4kash.api.marketplace.repository.PostulacionRepository;
import com.t4kash.api.marketplace.repository.TrabajoAsignadoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.Optional;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AttachmentServiceTest {
    @Mock
    private ArchivoAdjuntoRepository archivoRepository;
    @Mock
    private TareaRepository tareaRepository;
    @Mock
    private EntregaRepository entregaRepository;
    @Mock
    private TrabajoAsignadoRepository trabajoRepository;
    @Mock
    private PostulacionRepository postulacionRepository;
    @Mock
    private ObjectStorage objectStorage;

    private AttachmentService service;

    @BeforeEach
    void setUp() {
        service = new AttachmentService(
                archivoRepository,
                tareaRepository,
                entregaRepository,
                trabajoRepository,
                postulacionRepository,
                objectStorage
        );
    }

    @Test
    void rejectsFilesLargerThanTenMegabytes() {
        mockOwnedTask();
        byte[] content = new byte[(int) AttachmentService.MAX_FILE_SIZE + 1];
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "trabajo.pdf",
                "application/pdf",
                content
        );

        IllegalArgumentException error = assertThrows(
                IllegalArgumentException.class,
                () -> service.attachToTask(10, 1, file)
        );

        assertEquals("El archivo no puede superar los 10 MB.", error.getMessage());
        verify(objectStorage, never()).upload(any(), any(), any());
    }

    @Test
    void rejectsExecutableFiles() {
        mockOwnedTask();
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "programa.exe",
                "application/octet-stream",
                new byte[]{1, 2, 3}
        );

        IllegalArgumentException error = assertThrows(
                IllegalArgumentException.class,
                () -> service.attachToTask(10, 1, file)
        );

        assertTrue(error.getMessage().contains("Tipo de archivo no permitido"));
        verify(objectStorage, never()).upload(any(), any(), any());
    }

    @Test
    void uploadsFileAndStoresOnlyMetadata() {
        mockOwnedTask();
        when(objectStorage.bucketName()).thenReturn("t4kash-attachments");
        when(archivoRepository.saveAndFlush(any(ArchivoAdjunto.class)))
                .thenAnswer(invocation -> {
                    ArchivoAdjunto attachment = invocation.getArgument(0);
                    attachment.setIdArchivo(20);
                    return attachment;
                });
        byte[] content = "%PDF-1.7 contenido".getBytes(StandardCharsets.US_ASCII);
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "Diseño final.pdf",
                "application/pdf",
                content
        );

        AttachmentResponse response = service.attachToTask(10, 1, file);

        ArgumentCaptor<String> pathCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<byte[]> contentCaptor = ArgumentCaptor.forClass(byte[].class);
        verify(objectStorage).upload(
                pathCaptor.capture(),
                org.mockito.ArgumentMatchers.eq("application/pdf"),
                contentCaptor.capture()
        );
        assertArrayEquals(content, contentCaptor.getValue());
        assertTrue(pathCaptor.getValue().startsWith("tasks/10/"));
        assertEquals(20, response.idArchivo());
        assertEquals("Diseño final.pdf", response.nombreOriginal());
        assertEquals("attachments/20/download", response.rutaDescarga());

        ArgumentCaptor<ArchivoAdjunto> metadataCaptor =
                ArgumentCaptor.forClass(ArchivoAdjunto.class);
        verify(archivoRepository).saveAndFlush(metadataCaptor.capture());
        ArchivoAdjunto metadata = metadataCaptor.getValue();
        assertEquals("t4kash-attachments", metadata.getBucketStorage());
        assertEquals((long) content.length, metadata.getTamanoBytes());
    }

    @ParameterizedTest
    @CsvSource({
            // El contenido no es lo que dice la extension.
            "carnet.pdf,application/pdf,4D5A90000300000004000000FFFF0000",
            "carnet.pdf,application/pdf,3C68746D6C3E3C7363726970743E",
            "foto.png,image/png,FFD8FFE000104A464946",
            "foto.jpg,image/jpeg,89504E470D0A1A0A0000",
            "foto.webp,image/webp,524946460000000057415645",
            "nota.txt,text/plain,4D5A900003000000",
            "nota.txt,text/plain,255044462D312E37",
            "informe.doc,application/msword,504B030414000600",
            "informe.docx,application/octet-stream,504B030414000600666F746F2E6A7067",
            "datos.zip,application/zip,526172211A0700",
            // El tipo declarado contradice a la extension.
            "foto.png,application/pdf,89504E470D0A1A0A0000",
            "carnet.pdf,image/png,255044462D312E37"
    })
    void rejectsFilesWhoseContentIsNotWhatTheyClaim(String name, String type, String hex) {
        mockOwnedTask();
        MockMultipartFile file = new MockMultipartFile("file", name, type, HexFormat.of().parseHex(hex));

        assertThrows(IllegalArgumentException.class, () -> service.attachToTask(10, 1, file));
        verify(objectStorage, never()).upload(any(), any(), any());
    }

    @ParameterizedTest
    @CsvSource({
            "carnet.PDF,application/pdf,application/pdf,255044462D312E37",
            "foto.png,image/png,image/png,89504E470D0A1A0A0000",
            "foto.jpeg,image/jpeg,image/jpeg,FFD8FFE000104A464946",
            "foto.webp,,image/webp,524946460000000057454250",
            "nota.txt,text/plain;charset=UTF-8,text/plain,C2A1486F6C6121",
            "nota.txt,text/plain,text/plain,FFFE48006F00",
            "viejo.doc,application/msword,application/msword,D0CF11E0A1B11AE10000",
            "datos.zip,application/x-zip-compressed,application/zip,504B030414000600"
    })
    void acceptsTheAllowedTypesAndStoresTheOneTheContentConfirms(
            String name, String type, String storedType, String hex
    ) {
        mockOwnedTask();
        when(archivoRepository.saveAndFlush(any(ArchivoAdjunto.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        AttachmentResponse response = service.attachToTask(
                10, 1, new MockMultipartFile("file", name, type, HexFormat.of().parseHex(hex))
        );

        assertEquals(storedType, response.tipoMime());
    }

    @Test
    void acceptsAWordDocument() throws Exception {
        mockOwnedTask();
        when(archivoRepository.saveAndFlush(any(ArchivoAdjunto.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        ByteArrayOutputStream document = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(document)) {
            for (String entry : new String[] {"[Content_Types].xml", "word/document.xml"}) {
                zip.putNextEntry(new ZipEntry(entry));
                zip.write("<xml/>".getBytes(StandardCharsets.UTF_8));
            }
        }

        AttachmentResponse response = service.attachToTask(10, 1, new MockMultipartFile(
                "file", "informe.docx",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                document.toByteArray()
        ));

        assertEquals("informe.docx", response.nombreOriginal());
    }

    @Test
    void rejectsTaskAttachmentsFromUsersWhoDoNotOwnTheTask() {
        mockOwnedTask();
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "documento.pdf",
                "application/pdf",
                new byte[]{1, 2, 3}
        );

        assertThrows(
                ForbiddenOperationException.class,
                () -> service.attachToTask(10, 99, file)
        );
        verify(objectStorage, never()).upload(any(), any(), any());
    }

    @Test
    void anyLoggedInUserCanSeeTheAttachmentsOfAPublishedTask() {
        mockTaskInState("PUBLICADA");
        when(archivoRepository.findByIdTareaAndEstadoArchivoOrderByFechaSubidaDesc(10, "ACTIVO"))
                .thenReturn(java.util.List.of());

        assertTrue(service.listTaskAttachments(10, 99, false).isEmpty());
    }

    @Test
    void outsidersCannotSeeTheAttachmentsOfATaskThatIsNoLongerPublished() {
        mockTaskInState("ASIGNADA");
        when(postulacionRepository.existsByIdTareaAndIdEstudiante(10, 99)).thenReturn(false);
        when(trabajoRepository.findByIdTarea(10)).thenReturn(Optional.empty());

        assertThrows(ForbiddenOperationException.class, () -> service.listTaskAttachments(10, 99, false));
    }

    @Test
    void ownerApplicantAssignedStudentAndAdminKeepAccessAfterPublication() {
        mockTaskInState("ASIGNADA");
        when(archivoRepository.findByIdTareaAndEstadoArchivoOrderByFechaSubidaDesc(10, "ACTIVO"))
                .thenReturn(java.util.List.of());
        when(postulacionRepository.existsByIdTareaAndIdEstudiante(10, 20)).thenReturn(true);
        com.t4kash.api.marketplace.entity.TrabajoAsignado job =
                new com.t4kash.api.marketplace.entity.TrabajoAsignado();
        job.setIdEstudiante(30);
        when(postulacionRepository.existsByIdTareaAndIdEstudiante(10, 30)).thenReturn(false);
        when(trabajoRepository.findByIdTarea(10)).thenReturn(Optional.of(job));

        assertTrue(service.listTaskAttachments(10, 1, false).isEmpty());
        assertTrue(service.listTaskAttachments(10, 20, false).isEmpty());
        assertTrue(service.listTaskAttachments(10, 30, false).isEmpty());
        assertTrue(service.listTaskAttachments(10, 99, true).isEmpty());
    }

    private void mockTaskInState(String state) {
        Tarea task = new Tarea();
        task.setIdTarea(10);
        task.setIdCliente(1);
        task.setEstadoTarea(state);
        when(tareaRepository.findById(10)).thenReturn(Optional.of(task));
    }

    private void mockOwnedTask() {
        Tarea task = new Tarea();
        task.setIdTarea(10);
        task.setIdCliente(1);
        when(tareaRepository.findById(10)).thenReturn(Optional.of(task));
    }
}
