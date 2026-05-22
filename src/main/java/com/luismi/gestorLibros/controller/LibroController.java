package com.luismi.gestorLibros.controller;

import com.luismi.gestorLibros.entities.Libro;
import com.luismi.gestorLibros.repository.LibroRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

@RestController
@RequestMapping("/api/libros")
public class LibroController {

    @Autowired
    private LibroRepository libroRepository;

    private final String UPLOAD_DIR = "portadas/";

    //GET /api/libros
    @GetMapping
    public List<Libro> listar() {
        return libroRepository.findAll();
    }

    //GET /api/libros/{id}
    @GetMapping("/{id}")
    public ResponseEntity<Libro> obtener(@PathVariable Long id) {
        return libroRepository.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    //POST /api/libros
    @PostMapping
    public Libro insertar(@RequestBody Libro libro) {
        return libroRepository.save(libro);
    }

    //PUT /api/libros/{id}
    @PutMapping("/{id}")
    public ResponseEntity<Libro> modificar(@PathVariable Long id, @RequestBody Libro datos) {
        return libroRepository.findById(id)
                .map(libro -> {
                    libro.setTitulo(datos.getTitulo());
                    libro.setAutor(datos.getAutor());
                    libro.setPrecio(datos.getPrecio());
                    libro.setFechaPublicacion(datos.getFechaPublicacion());
                    return ResponseEntity.ok(libroRepository.save(libro));
                })
                .orElse(ResponseEntity.notFound().build());
    }

    //DELETE /api/libros/{id}
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> borrar(@PathVariable Long id) {
        return libroRepository.findById(id)
                .map(libro -> {
                    libroRepository.delete(libro);
                    return ResponseEntity.noContent().<Void>build();
                })
                .orElse(ResponseEntity.notFound().build());
    }

    //POST /api/libros/{id}/portada
    @PostMapping("/{id}/portada")
    public ResponseEntity<Libro> subirPortada(@PathVariable Long id, @RequestParam("archivo") MultipartFile archivo) {
        return libroRepository.findById(id)
                .map(libro -> {
                    try {
                        File dir = new File(UPLOAD_DIR);
                        if (!dir.exists()) dir.mkdirs();

                        String nombreArchivo = id + "_" + archivo.getOriginalFilename();
                        Path ruta = Paths.get(UPLOAD_DIR + nombreArchivo);
                        Files.write(ruta, archivo.getBytes());

                        libro.setRutaPortada(nombreArchivo);
                        return ResponseEntity.ok(libroRepository.save(libro));
                    } catch (IOException e) {
                        return ResponseEntity.internalServerError().<Libro>build();
                    }
                })
                .orElse(ResponseEntity.notFound().build());
    }

    //GET /api/libros/{id}/portada
    @GetMapping("/{id}/portada")
    public ResponseEntity<Resource> descargarPortada(@PathVariable Long id) {
        return libroRepository.findById(id)
                .map(libro -> {
                    try {
                        Path ruta = Paths.get(UPLOAD_DIR + libro.getRutaPortada());
                        Resource recurso = new UrlResource(ruta.toUri());
                        return ResponseEntity.ok()
                                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + libro.getRutaPortada() + "\"")
                                .contentType(MediaType.IMAGE_JPEG)
                                .body(recurso);
                    } catch (Exception e) {
                        return ResponseEntity.notFound().<Resource>build();
                    }
                })
                .orElse(ResponseEntity.notFound().build());
    }

    //GET /api/libros/export/json
    @GetMapping("/export/json")
    public ResponseEntity<Resource> exportar() {
        try {
            List<Libro> libros = libroRepository.findAll();
            ObjectMapper mapper = new ObjectMapper();
            mapper.registerModule(new JavaTimeModule());

            File dir = new File("exports/");
            if (!dir.exists()) dir.mkdirs();

            Path ruta = Paths.get("exports/catalogo.json");
            mapper.writeValue(ruta.toFile(), libros);

            Resource recurso = new UrlResource(ruta.toUri());
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"catalogo.json\"")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(recurso);
        } catch (Exception e) {
            return ResponseEntity.internalServerError().build();
        }
    }

    //POST /api/libros/import/json
    @PostMapping("/import/json")
    public ResponseEntity<List<Libro>> importar(@RequestParam("archivo") MultipartFile archivo) {
        try {
            ObjectMapper mapper = new ObjectMapper();
            mapper.registerModule(new JavaTimeModule());

            List<Libro> libros = mapper.readValue(
                    archivo.getBytes(),
                    mapper.getTypeFactory().constructCollectionType(List.class, Libro.class)
            );

            libros.forEach(l -> l.setId(null));
            return ResponseEntity.ok(libroRepository.saveAll(libros));
        } catch (Exception e) {
            return ResponseEntity.internalServerError().build();
        }
    }
}