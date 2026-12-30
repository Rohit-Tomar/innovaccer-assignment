package com.rohit.assignment.support;

import java.io.IOException;

import com.rohit.assignment.config.AppProperties;

import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.ClassPathResource;

/** Loads the real YAML files, so unit tests check the settings we ship. */
public final class TestSettings {

	private TestSettings() {
	}

	public static AppProperties load() {
		StandardEnvironment environment = new StandardEnvironment();
		for (String file : new String[] { "application.yml", "nicknames.yml" }) {
			try {
				new YamlPropertySourceLoader().load(file, new ClassPathResource(file))
						.forEach(environment.getPropertySources()::addLast);
			}
			catch (IOException e) {
				throw new IllegalStateException(e);
			}
		}
		return Binder.get(environment).bind("app", AppProperties.class).get();
	}
}
