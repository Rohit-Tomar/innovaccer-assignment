package com.rohit.assignment;

import static com.rohit.assignment.support.Members.json;
import static com.rohit.assignment.support.Members.member;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import com.rohit.assignment.auth.AuthProperties;
import com.rohit.assignment.config.AppProperties;
import com.rohit.assignment.enums.OptOutStatus;
import com.rohit.assignment.mapper.source.MappingResult;
import com.rohit.assignment.mapper.source.MemberRecordFactory;
import com.rohit.assignment.mapper.source.impl.MemberV1MapperImpl;
import com.rohit.assignment.model.MemberRecord;
import com.rohit.assignment.support.Members;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;

/** Business values change in YAML alone, and a bad value stops the app at startup. */
class SettingsTest {

	@EnableConfigurationProperties({ AppProperties.class, AuthProperties.class })
	static class Settings {
	}

	private final ApplicationContextRunner app = new ApplicationContextRunner()
			.withInitializer(new ConfigDataApplicationContextInitializer())
			.withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
			.withUserConfiguration(Settings.class)
			.withPropertyValues("app.auth.api-keys[0].tenant=t", "app.auth.api-keys[0].key=0123456789abcdef");

	@Test
	void newMeasureAndNewOptOutValueNeedNoCode() {
		app.withPropertyValues("app.measures[0].code=CBP", "app.measures[0].window-start.year-offset=0",
				"app.measures[0].window-start.month-day=01-01", "app.opt-out.opted-out-values=Y,STOP").run(context -> {
					AppProperties settings = context.getBean(AppProperties.class);
					assertThat(settings.measure("CBP")).isPresent();
					var row = (MappingResult.Valid<MemberRecord>) new MemberV1MapperImpl(Members.JSON, new MemberRecordFactory(settings), settings)
							.map(json(member("A", "outreach_opt_out", "stop", "open_gaps", List.of("CBP"))));
					assertThat(row.value().optOut()).isEqualTo(OptOutStatus.OPTED_OUT);
				});
	}

	@ParameterizedTest
	@ValueSource(strings = { "app.ingest.max-parallel=0", "app.priority.max-weeks=-1", "app.auth.api-keys[0].key=short",
			"app.measures[0].window-start.month-day=13-40", "app.ingest.lock-timeout=soon" })
	void badSettingStopsStartup(String setting) {
		app.withPropertyValues(setting.contains("measures")
				? new String[] { "app.measures[0].code=GSD", "app.measures[0].window-start.year-offset=0", setting }
				: setting.contains("api-keys") ? new String[] { "app.auth.api-keys[0].tenant=t", setting }
						: new String[] { setting })
				.run(context -> assertThat(context).hasFailed());
	}
}
