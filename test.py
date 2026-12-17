import csv
import io
import unittest

from app_helpers import (
    CLAVE_TUTORIAL_COMPLETADO,
    filas_inventario,
    formatear_fecha_prestamo,
    preparar_csv,
    tutorial_requerido,
)


class TutorialTest(unittest.TestCase):
    def test_tutorial_aparece_para_cuenta_nueva_y_solo_una_vez(self):
        self.assertTrue(tutorial_requerido({}, False))
        self.assertTrue(
            tutorial_requerido({CLAVE_TUTORIAL_COMPLETADO: False}, False)
        )
        self.assertFalse(
            tutorial_requerido({CLAVE_TUTORIAL_COMPLETADO: True}, False)
        )

    def test_tutorial_aparece_en_cada_sesion_de_invitado(self):
        self.assertTrue(
            tutorial_requerido({CLAVE_TUTORIAL_COMPLETADO: True}, True)
        )


class InventarioTest(unittest.TestCase):
    def test_filas_usan_etiquetas_en_espanol_y_estado_legible(self):
        filas = filas_inventario(
            [
                {"codigo": "FUT-01", "disponible": True},
                {
                    "codigo": "BAS-01",
                    "disponible": False,
                    "prestado_a": "Ana",
                    "fecha_prestamo": "2026-12-17",
                },
            ]
        )

        self.assertEqual(
            filas,
            [
                {
                    "Código": "FUT-01",
                    "Estado": "Disponible",
                    "Prestado a": "",
                    "Fecha del préstamo": "",
                },
                {
                    "Código": "BAS-01",
                    "Estado": "Prestado",
                    "Prestado a": "Ana",
                    "Fecha del préstamo": "17/12/2026",
                },
            ],
        )

    def test_fecha_invalida_se_informa_en_espanol(self):
        self.assertEqual(formatear_fecha_prestamo("fecha-incorrecta"), "Fecha no válida")

    def test_csv_exporta_titulos_en_espanol_y_no_expone_columnas_internas(self):
        contenido = preparar_csv(
            [{"codigo": "FUT-01", "disponible": True}]
        ).decode("utf-8-sig")
        filas = list(csv.reader(io.StringIO(contenido)))

        self.assertEqual(
            filas[0],
            ["Código", "Estado", "Prestado a", "Fecha del préstamo"],
        )
        self.assertEqual(
            filas[1],
            ["FUT-01", "Disponible", "", ""],
        )


if __name__ == "__main__":
    unittest.main()