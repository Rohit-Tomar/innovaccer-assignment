package com.rohit.assignment.mapper.response;

import com.rohit.assignment.dto.response.WorklistResponse;
import com.rohit.assignment.model.GoldenRecord;
import com.rohit.assignment.model.WorklistEntry;
import com.rohit.assignment.model.WorklistPage;

import org.springframework.stereotype.Component;

@Component
public class WorklistResponseMapper {

	public WorklistResponse toResponse(WorklistPage page) {
		return new WorklistResponse(page.calculatedAt(), page.total(), page.page(), page.size(),
				page.entries().stream().map(WorklistResponseMapper::toItem).toList());
	}

	private static WorklistResponse.Item toItem(WorklistEntry entry) {
		GoldenRecord member = entry.member();
		return new WorklistResponse.Item(member.primaryMemberId(), member.memberIds(), entry.priority(), member.riskScore(),
				entry.weeksSinceContact(), member.openGaps(), member.firstName(), member.lastName(), member.phone(),
				member.preferredLanguage(), member.careManager(), member.lastContactAt(), member.lastContactOutcome(),
				member.dataFlags().stream().map(Enum::name).sorted().toList());
	}
}
