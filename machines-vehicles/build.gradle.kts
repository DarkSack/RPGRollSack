plugins {
    id("rpgroll.addon-conventions")
}

group = "com.sack"
version = "1.0.2"

base.archivesName.set("RPGRoll-Vehicles")

dependencies {
    // En el servidor la da RPGRoll-Utilities (depend). Además del paquete api se usan su inventario y sus tablas.
    compileOnly(project(":utilities"))
    compileOnly(project(":workers")) // opcional (softdepend): sus maquinistas atienden las plantas
    testImplementation(project(":utilities"))
    testImplementation("org.xerial:sqlite-jdbc:3.49.1.0")
}
