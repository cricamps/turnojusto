package cl.turnojusto.asignacion.propuesta;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/** Columnas NUMBER(1) de Oracle (0/1) como booleanos de Java. */
@Converter
public class BooleanoNumerico implements AttributeConverter<Boolean, Integer> {

    @Override
    public Integer convertToDatabaseColumn(Boolean valor) {
        return Boolean.TRUE.equals(valor) ? 1 : 0;
    }

    @Override
    public Boolean convertToEntityAttribute(Integer valor) {
        return valor != null && valor == 1;
    }
}
