/*
 * Copyright (C) 2026 denkbares GmbH
 *
 * This is free software; you can redistribute it and/or modify it under the
 * terms of the GNU Lesser General Public License as published by the Free
 * Software Foundation; either version 3 of the License, or (at your option) any
 * later version.
 *
 * This software is distributed in the hope that it will be useful, but WITHOUT
 * ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS
 * FOR A PARTICULAR PURPOSE. See the GNU Lesser General Public License for more
 * details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this software; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin St, Fifth Floor, Boston, MA 02110-1301 USA, or see the FSF
 * site: http://www.fsf.org.
 */
package de.d3web.costbenefit.inference;

import java.io.IOException;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import com.denkbares.plugin.test.InitPluginManager;
import de.d3web.core.inference.PSConfig;
import de.d3web.core.knowledge.KnowledgeBase;
import de.d3web.core.manage.KnowledgeBaseUtils;
import de.d3web.core.session.Session;
import de.d3web.core.session.SessionFactory;
import de.d3web.costbenefit.CostBenefitUtil;
import de.d3web.costbenefit.ids.IterativeDeepeningSearchAlgorithm;
import de.d3web.costbenefit.model.SearchModel;

import static org.junit.Assert.*;

/**
 * Tests the {@link DefaultAbortStrategy} for searches performed on a copy of the session (e.g. with the open CB init
 * test steps applied), while the search algorithm notifies the steps with the original session, as the A* search
 * does.
 *
 * @author Albrecht Striffler (denkbares GmbH) + Claude
 * @created 08.12.2026
 */
public class TestDefaultAbortStrategy {

	private Session session;

	@BeforeClass
	public static void initPlugins() throws IOException {
		InitPluginManager.init();
	}

	@Before
	public void createSession() {
		KnowledgeBase base = KnowledgeBaseUtils.createKnowledgeBase();
		PSMethodCostBenefit costBenefit = new PSMethodCostBenefit();
		costBenefit.setSearchAlgorithm(new IterativeDeepeningSearchAlgorithm());
		base.addPSConfig(new PSConfig(PSConfig.PSState.active, costBenefit, "PSMethodCostBenefit",
				"d3web-CostBenefit", 6));
		session = SessionFactory.createSession(base);
	}

	@Test
	public void stepsOfSearchOnCopiedSessionAreCounted() throws AbortException {
		DefaultAbortStrategy strategy = new DefaultAbortStrategy(2, 1);
		Session copy = CostBenefitUtil.createSearchCopy(session);
		SearchModel model = new SearchModel(copy);
		strategy.init(model);

		strategy.nextStep(null, session);
		assertEquals(1, model.getRunningSteps());
		assertEquals(1, strategy.getSteps(session));
		assertEquals(1, strategy.getSteps(copy));
		assertFalse(strategy.isAnyTargetReached(session));

		// the maximum steps are reached (without reaching a target, increasing factor 1)
		assertThrows(AbortException.class, () -> strategy.nextStep(null, session));
		assertEquals(2, model.getRunningSteps());
	}

	@Test
	public void searchOnCopiedSessionIsAbortedForOriginalSession() {
		DefaultAbortStrategy strategy = new DefaultAbortStrategy(100, 1);
		SearchModel model = new SearchModel(CostBenefitUtil.createSearchCopy(session));
		strategy.init(model);

		strategy.abort(session);
		assertThrows(AbortException.class, () -> strategy.nextStep(null, session));
	}

	@Test
	public void searchOnCopiedSessionCountsItsOwnSteps() throws AbortException {
		DefaultAbortStrategy strategy = new DefaultAbortStrategy(2, 1);
		// a previous search on the original session has been aborted
		SearchModel previous = new SearchModel(session);
		strategy.init(previous);
		strategy.nextStep(null, session);
		assertThrows(AbortException.class, () -> strategy.nextStep(null, session));

		// a new search on a copy of the session starts counting again, for its own search model
		SearchModel model = new SearchModel(CostBenefitUtil.createSearchCopy(session));
		strategy.init(model);
		strategy.nextStep(null, session);
		assertEquals(1, model.getRunningSteps());
		assertEquals(2, previous.getRunningSteps());
	}
}
