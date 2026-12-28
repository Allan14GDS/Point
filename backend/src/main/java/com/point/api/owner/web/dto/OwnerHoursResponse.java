package com.point.api.owner.web.dto;

import com.point.api.establishment.web.dto.OperatingStatusResponse;
import com.point.api.establishment.web.dto.RegularHoursResponse;

import java.util.List;

/** Grade salva (7 linhas) e o status resultante agora: a mudança já vale para o chat. */
public record OwnerHoursResponse(List<RegularHoursResponse> regularHours, OperatingStatusResponse status) {
}
