package com.t4kash.api.marketplace.service;

import com.t4kash.api.marketplace.entity.ArchivoAdjunto;
import com.t4kash.api.marketplace.repository.ArchivoAdjuntoRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.util.Collection;

/**
 * Borra de Storage los archivos de cuentas eliminadas. La fila queda POR_BORRAR hasta que Storage
 * confirma: si falla, no se pierde el rastro de un documento personal que sigue guardado.
 */
@Service
public class PersonalFileCleaner {
    private static final String TO_DELETE = "POR_BORRAR";
    private static final int BATCH = 50;

    private final ArchivoAdjuntoRepository fileRepository;
    private final ObjectStorage objectStorage;

    public PersonalFileCleaner(ArchivoAdjuntoRepository fileRepository, ObjectStorage objectStorage) {
        this.fileRepository = fileRepository;
        this.objectStorage = objectStorage;
    }

    /** Para en el primer fallo: insistir con el resto solo haria esperar a la persona. */
    public void deleteNow(Collection<Integer> fileIds) {
        for (ArchivoAdjunto file : fileRepository.findAllById(fileIds)) {
            if (!delete(file)) {
                return;
            }
        }
    }

    public int retryPending() {
        int deleted = 0;
        for (ArchivoAdjunto file : fileRepository.findByEstadoArchivoOrderByIdArchivo(
                TO_DELETE, PageRequest.of(0, BATCH)
        )) {
            if (delete(file)) {
                deleted++;
            }
        }
        return deleted;
    }

    private boolean delete(ArchivoAdjunto file) {
        if (!objectStorage.delete(file.getRutaStorage())) {
            return false;
        }
        fileRepository.deleteById(file.getIdArchivo());
        return true;
    }
}
