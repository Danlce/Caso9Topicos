package com.example.proyecto.entity;

import java.time.LocalDate;

import jakarta.persistence.*;

@Entity
@Table (name = "graduado")
public class Graduado{
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Integer idGraduado;
	
	private String nombre;
	
	@Column(unique = true, nullable = false, length = 30)
	private String documento;
	
	private String carrera;
	
	private LocalDate fecha_graduacion;
	
	@ManyToOne
	@JoinColumn(name = "id_universidad")
	private Universidad universidad;
	
	public Integer getIdGraduado() {
		return idGraduado;
	}

	public void setIdGraduado(Integer id) {
		this.idGraduado = id;
	}

	public Universidad getUniversidad() {
	    return universidad;
	}

	public void setUniversidad(Universidad universidad) {
	    this.universidad = universidad;
	}
	
	public String getNombre() {
		return nombre;
	}

	public void setNombre(String nombre) {
		this.nombre = nombre;
	}

	public String getDocumento() {
		return documento;
	}

	public void setDocumento(String documento) {
		this.documento = documento;
	}

	public String getCarrera() {
		return carrera;
	}

	public void setCarrera(String carrera) {
		this.carrera = carrera;
	}

	public LocalDate getFecha_graduacion() {
		return fecha_graduacion;
	}

	public void setFecha_graduacion(LocalDate fechaGraduacion) {
		this.fecha_graduacion = fechaGraduacion;
	}
}