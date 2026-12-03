plugins {
    id("rpgroll.addon-conventions")
}

group = "com.sack"
version = "0.1.0"

base.archivesName.set("RPGRoll-Utilities-Machines")

dependencies {
    // En el servidor la da RPGRoll-Utilities (depend); aquí solo se usa su paquete api.
    compileOnly(project(":utilities"))

    // Las pruebas leen blocks/ y recipes.yml con las reglas y los materiales de la base.
    testImplementation(project(":utilities"))
}
