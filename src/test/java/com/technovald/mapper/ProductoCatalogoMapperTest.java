package com.technovald.mapper;

import com.technovald.document.EspecificacionGrupo;
import com.technovald.document.EspecificacionItem;
import com.technovald.document.Imagen;
import com.technovald.document.ProductoDocumento;
import com.technovald.dto.request.ProductoCatalogoRequest;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProductoCatalogoMapperTest {

    private final ProductoCatalogoMapper mapper = new ProductoCatalogoMapper(new ComentarioMapper());

    @Test
    void conservaGaleriaYEspecificacionesEnUnaEdicionParcial() {
        ProductoDocumento existente = ProductoDocumento.builder()
                .ean("EAN1")
                .titulo("Título anterior")
                .nombreCorto("Anterior")
                .imagenes(List.of(Imagen.builder()
                        .urlAlta("https://img/1.jpg")
                        .esPrincipal(true)
                        .build()))
                .especificaciones(List.of(EspecificacionGrupo.builder()
                        .grupo("Pantalla")
                        .items(List.of(EspecificacionItem.builder()
                                .nombre("Tamaño")
                                .valor("15 pulgadas")
                                .build()))
                        .build()))
                .build();
        ProductoCatalogoRequest request = ProductoCatalogoRequest.builder()
                .ean("ean1")
                .titulo("Título nuevo")
                .build();

        ProductoDocumento resultado = mapper.toDocumento(request, existente);

        assertSame(existente, resultado);
        assertEquals(1, resultado.getImagenes().size());
        assertEquals("https://img/1.jpg", resultado.getImagenes().get(0).getUrlAlta());
        assertEquals(1, resultado.getEspecificaciones().size());
        assertEquals("Pantalla", resultado.getEspecificaciones().get(0).getGrupo());
        assertEquals("Título nuevo", resultado.getTitulo());
    }

    @Test
    void usaListasVaciasEnUnAltaSinGaleriaNiEspecificaciones() {
        ProductoCatalogoRequest request = ProductoCatalogoRequest.builder()
                .ean("EAN2")
                .titulo("Producto nuevo")
                .build();

        ProductoDocumento resultado = mapper.toDocumento(request, null);

        assertNotNull(resultado.getImagenes());
        assertNotNull(resultado.getEspecificaciones());
        assertTrue(resultado.getImagenes().isEmpty());
        assertTrue(resultado.getEspecificaciones().isEmpty());
    }
}
