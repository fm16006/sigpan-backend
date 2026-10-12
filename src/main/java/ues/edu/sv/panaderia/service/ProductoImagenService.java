package ues.edu.sv.panaderia.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import ues.edu.sv.panaderia.config.TipoEvento;
import ues.edu.sv.panaderia.excepcion.RecursoNoEncontradoException;
import ues.edu.sv.panaderia.modelo.dto.response.ProductoResponse;
import ues.edu.sv.panaderia.modelo.entity.Producto;
import ues.edu.sv.panaderia.modelo.mapper.ProductoMapper;
import ues.edu.sv.panaderia.repository.ProductoRepository;

/** Une el producto con el almacenamiento. Deja ProductoService sin tocar. */
@Service
@RequiredArgsConstructor
public class ProductoImagenService {

    private static final String CARPETA = "productos";

    private final ProductoRepository productoRepository;
    private final ProductoMapper productoMapper;
    private final AlmacenamientoService almacenamiento;
    private final LogService logService;
    private final ObjectMapper objectMapper;


    @Transactional
    public ProductoResponse subir(Integer id, MultipartFile archivo) {
        Producto producto = buscar(id);
        String blobAnterior = producto.getImagenBlob();

        AlmacenamientoService.ArchivoSubido subido =
                almacenamiento.subirImagen(archivo, CARPETA + "/" + id);

        producto.setImagenBlob(subido.nombreBlob());
        producto.setImagenUrl(subido.url());
        producto = productoRepository.save(producto);

        // Se borra despues de guardar: si falla la subida, la imagen vieja sigue sirviendo.
        almacenamiento.eliminar(blobAnterior);
        logService.guardar(String.valueOf(TipoEvento.REGISTRO_INFORMACION),"Se guardo un imagen", producto.getImagenUrl());
        return productoMapper.toResponse(producto);
    }

    @Transactional
    public ProductoResponse eliminar(Integer id) {
        Producto producto = buscar(id);

        almacenamiento.eliminar(producto.getImagenBlob());
        producto.setImagenBlob(null);
        producto.setImagenUrl(null);
        logService.guardar(String.valueOf(TipoEvento.ELIMINAR_INFORMACION),"Se elimino un imagen", null);
        return productoMapper.toResponse(productoRepository.save(producto));
    }

    private Producto buscar(Integer id) {
        return productoRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("El producto no existe."));
    }
}
