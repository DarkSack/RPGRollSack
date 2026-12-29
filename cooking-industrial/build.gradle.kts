plugins {
    id("rpgroll.addon-conventions")
}

group = "com.sack"
version = "0.9.0"

base.archivesName.set("RPGRoll-Cooking-Industrial")

evaluationDependsOn(":cooking") // las pruebas usan sus ítems simulados

dependencies {
    // En el servidor las dan RPGRoll-Cooking y RPGRoll-Utilities (depend). De Utilities, además del paquete api, su máquina.
    compileOnly(project(":cooking"))
    compileOnly(project(":utilities"))
    testImplementation(project(":cooking"))
    testImplementation(project(":utilities"))
    testImplementation(rootProject.project(":cooking").extensions.getByType<SourceSetContainer>()["test"].output)
}
