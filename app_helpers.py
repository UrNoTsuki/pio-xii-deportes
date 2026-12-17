import csv
import io
from datetime import datetime
from typing import Mapping, Optional


CLAVE_TUTORIAL_COMPLETADO = "pio_xii_tutorial_completado"
ENCABEZADOS_INVENTARIO = [
    "Código",
    "Estado",
    "Prestado a",
    "Fecha del préstamo",
]


def tutorial_requerido(
    metadatos_usuario: Optional[Mapping[str, object]], es_invitado: bool
) -> bool:
    if es_invitado:
        return True
    return not bool(
        (metadatos_usuario or {}).get(CLAVE_TUTORIAL_COMPLETADO, False)
    )


def formatear_fecha_prestamo(fecha: object) -> str:
    if not fecha:
        return ""
    try:
        instante = datetime.fromisoformat(str(fecha).replace("Z", "+00:00"))
    except ValueError:
        return "Fecha no válida"
    if instante.tzinfo is not None:
        instante = instante.astimezone()
    tiene_hora = any(
        (instante.hour, instante.minute, instante.second, instante.microsecond)
    )
    formato = "%d/%m/%Y %H:%M" if tiene_hora else "%d/%m/%Y"
    return instante.strftime(formato)


def filas_inventario(balones: list[dict]) -> list[dict[str, str]]:
    filas = []
    for balon in balones:
        disponible = balon.get("disponible") is True
        filas.append(
            {
                "Código": str(balon.get("codigo") or ""),
                "Estado": "Disponible" if disponible else "Prestado",
                "Prestado a": (
                    ""
                    if disponible
                    else str(balon.get("prestado_a") or "Sin nombre")
                ),
                "Fecha del préstamo": (
                    ""
                    if disponible
                    else formatear_fecha_prestamo(balon.get("fecha_prestamo"))
                ),
            }
        )
    return filas


def preparar_csv(balones: list[dict]) -> bytes:
    salida = io.StringIO(newline="")
    escritor = csv.DictWriter(
        salida,
        fieldnames=ENCABEZADOS_INVENTARIO,
        extrasaction="ignore",
    )
    escritor.writeheader()
    escritor.writerows(filas_inventario(balones))
    return salida.getvalue().encode("utf-8-sig")
