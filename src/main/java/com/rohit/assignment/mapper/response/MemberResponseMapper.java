package com.rohit.assignment.mapper.response;

import com.rohit.assignment.dto.response.MemberResponse;
import com.rohit.assignment.model.GoldenRecord;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", uses = EnumNames.class, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface MemberResponseMapper {

	// doNotContact() is calculated and not a record component, so MapStruct cannot find it by itself.
	@Mapping(target = "memberId", source = "primaryMemberId")
	@Mapping(target = "doNotContact", expression = "java(member.doNotContact())")
	MemberResponse toResponse(GoldenRecord member);
}
