package com.rohit.assignment.mapper.response;

import com.rohit.assignment.dto.response.WorklistResponse;
import com.rohit.assignment.model.WorklistEntry;
import com.rohit.assignment.model.WorklistPage;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", uses = EnumNames.class, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface WorklistResponseMapper {

	@Mapping(target = "items", source = "entries")
	WorklistResponse toResponse(WorklistPage page);

	// "." copies every field of the member that has the same name.
	@Mapping(target = ".", source = "member")
	@Mapping(target = "memberId", source = "member.primaryMemberId")
	WorklistResponse.Item toItem(WorklistEntry entry);
}
