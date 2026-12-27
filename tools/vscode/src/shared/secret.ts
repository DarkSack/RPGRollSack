/** Nombres de clave que guardan algo que no se enseña ni se copia en bloque. */
const NAME = String.raw`([\w-]*[-_])?(password|secret|api-?key|access-?key|secret-?key|licen[cs]e(-key)?|webhook(-url)?|auth-header-value|(bot|api|auth|access)[-_]token)`;
export const isSecretKey = (key: string) => new RegExp(`^${NAME}$`, "i").test(key);
/** Alguna de esas claves tiene algo puesto. */
export const hasSecret = (text: string) => new RegExp(String.raw`^[ \t]*["']?${NAME}["']?[ \t]*:[ \t]*(?!(""|''|null|~)?[ \t]*(#.*)?\r?$)\S`, "im").test(text);
