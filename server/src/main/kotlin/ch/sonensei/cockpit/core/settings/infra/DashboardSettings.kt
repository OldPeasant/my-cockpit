package ch.sonensei.cockpit.core.settings.infra

import ch.sonensei.cockpit.core.settings.domain.SettingDefinition
import ch.sonensei.cockpit.core.settings.domain.SettingType
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

/** The settings of the clients' dashboard (SPEC.md §8.7), registered with the settings service. */
@Configuration(proxyBeanMethods = false)
class DashboardSettings {
	@Bean
	fun dashboardWidgetsSetting(): SettingDefinition<List<String>> = DASHBOARD_WIDGETS

	companion object {
		/** Suffix of a hidden widget's entry in [DASHBOARD_WIDGETS]. */
		const val HIDDEN = ":hidden"

		/** The High prio widget (SPEC.md §8.7): shown by default, right after Today. */
		const val HIGH_PRIO = "highPrio"
		const val TODAY = "today"

		/** Most entries a stored layout may have (the [DASHBOARD_WIDGETS] list limit). */
		const val MAX_WIDGETS = 50

		/**
		 * The dashboard widgets in the order they are shown: a widget id (e.g. `today`), or `<id>:hidden` for a hidden
		 * one. Only the clients read the ids; widgets missing from the list are shown after the others. Empty: the
		 * clients' default layout (which places High prio right after Today). A stored layout from before the High prio
		 * widget gets it added, shown, right after Today (see [withHighPrio]).
		 */
		val DASHBOARD_WIDGETS =
			SettingDefinition(
				"dashboardWidgets",
				SettingType.TextList(maxItems = MAX_WIDGETS, maxLength = 60, normalize = ::withHighPrio),
				emptyList(),
				"Dashboard widgets in display order; `<id>:hidden` for hidden ones",
			)

		/**
		 * [layout] with the High prio widget: unchanged when it is empty (the clients' default) or already lists the
		 * widget (shown or hidden); otherwise `highPrio` is inserted, shown, right after the Today entry, or at the end
		 * when Today is not listed (clients then show it before Today, which they append as missing). The other
		 * entries keep their order. A layout that already has [MAX_WIDGETS] entries stays unchanged, so the result never
		 * exceeds the list limit (clients append the missing widget anyway).
		 */
		fun withHighPrio(layout: List<String>): List<String> {
			if (layout.isEmpty() || layout.size >= MAX_WIDGETS || layout.any { it == HIGH_PRIO || it == HIGH_PRIO + HIDDEN }) return layout
			val today = layout.indexOfFirst { it == TODAY || it == TODAY + HIDDEN }
			return if (today < 0) layout + HIGH_PRIO else layout.toMutableList().apply { add(today + 1, HIGH_PRIO) }
		}
	}
}
