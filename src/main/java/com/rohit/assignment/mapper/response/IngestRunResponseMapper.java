package com.rohit.assignment.mapper.response;

import com.rohit.assignment.dto.response.IngestResult;
import com.rohit.assignment.dto.response.StatusResponse;
import com.rohit.assignment.model.IngestRun;

import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface IngestRunResponseMapper {

	IngestResult toResult(IngestRun run);

	StatusResponse.LastIngest toLastIngest(IngestRun run);
}
