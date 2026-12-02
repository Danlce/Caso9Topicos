package com.example.proyecto;

import java.time.Duration;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

public class GuardarGraduado {

    private WebDriver driver;
    private WebDriverWait wait;

    @BeforeEach
    public void setUp() {

        driver = new ChromeDriver();

        driver.manage().window().maximize();

        wait = new WebDriverWait(driver, Duration.ofSeconds(10));
    }

    @Test
    public void agregarGraduado() throws InterruptedException {

        // 1. Abrir la página de graduados
        driver.get("http://localhost:8080/graduados");

        Thread.sleep(2000);

        // 2. Presionar el botón "+ Agregar Graduado"
        WebElement botonAgregar = wait.until(
            ExpectedConditions.elementToBeClickable(
                By.xpath("//button[contains(text(),'Agregar Graduado')]")
            )
        );

        botonAgregar.click();

        Thread.sleep(2000);

        // 3. Esperar a que aparezca el modal
        wait.until(
            ExpectedConditions.visibilityOfElementLocated(
                By.id("modalGraduado")
            )
        );

        Thread.sleep(1000);

        // 4. Llenar Documento
        WebElement documento = wait.until(
            ExpectedConditions.visibilityOfElementLocated(
                By.id("documento")
            )
        );

        documento.clear();
        documento.sendKeys("8-999-1234");

        Thread.sleep(1000);

        // 5. Llenar Carrera
        WebElement carrera = driver.findElement(By.id("carrera"));

        carrera.clear();
        carrera.sendKeys("Ingenieria de Sistemas");

        Thread.sleep(1000);

        // 6. Llenar Nombre completo
        WebElement nombre = driver.findElement(By.id("nombre"));

        nombre.clear();
        nombre.sendKeys("Juan Perez");

        Thread.sleep(1000);

        // 7. Llenar Fecha de graduación
        WebElement fecha = driver.findElement(By.id("fecha_graduacion"));

        fecha.clear();
        fecha.sendKeys("07-09-2026");

        Thread.sleep(1000);

        // 8. Llenar ID de Universidad
        WebElement idUniversidad = driver.findElement(By.id("idUniversidad"));

        idUniversidad.clear();
        idUniversidad.sendKeys("1");

        Thread.sleep(2000);

        // 9. Presionar "Guardar Graduado"
        WebElement botonGuardar = wait.until(
            ExpectedConditions.elementToBeClickable(
                By.xpath("//form[@id='formGraduado']//button[@type='submit']")
            )
        );

        botonGuardar.click();

        // Pausa para poder ver el resultado
        Thread.sleep(3000);
    }

    @AfterEach
    public void tearDown() {

        if (driver != null) {
            driver.quit();
        }
    }
}