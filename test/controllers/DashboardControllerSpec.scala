/*
 * Copyright 2024 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package controllers

import base.ControllerWithoutFormSpec
import config.{AppConfig, PaginationConfig}
import models._
import models.declaration.submissions.EnhancedStatus.GOODS_ARRIVED
import models.declaration.submissions.RequestType.SubmissionRequest
import models.declaration.submissions.StatusGroup.{SeizedOrDestroyedStatuses, SubmittedStatuses}
import models.declaration.submissions.{Action, Submission}
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers._
import org.mockito.Mockito.{never, reset, verify, when}
import play.api.test.FakeRequest
import play.api.test.Helpers._
import play.twirl.api.HtmlFormat
import views.dashboard.DashboardHelper.toDashboard
import views.html.dashboard.dashboard

import java.time.{ZoneOffset, ZonedDateTime}
import java.util.UUID
import scala.concurrent.Future

class DashboardControllerSpec extends ControllerWithoutFormSpec {

  val dateTime = ZonedDateTime.now(ZoneOffset.UTC)

  private val uuid = UUID.randomUUID.toString

  private val action = Action("conversationID", SubmissionRequest, dateTime, None, Some(uuid), versionNo = 1)

  private val pageOfSubmissions = {
    val uuid = UUID.randomUUID.toString
    val submission = Submission(uuid, "eori", "lrn", None, None, Some(GOODS_ARRIVED), Some(dateTime), Seq(action), Some(uuid))
    PageOfSubmissions(SubmittedStatuses, 1, Seq(submission))
  }

  private val dashboard = mock[dashboard]
  private val paginationConfig = mock[PaginationConfig]
  private val appConfig = mock[AppConfig]

  val controller =
    new DashboardController(mockAuthAction, mockVerifiedEmailAction, mockCustomsDeclareExportsConnector, paginationConfig, appConfig, mcc, dashboard)(
      ec
    )

  override protected def beforeEach(): Unit = {
    super.beforeEach()

    authorizedUser()
    when(dashboard.apply(any())(any(), any())).thenReturn(HtmlFormat.empty)
    when(paginationConfig.itemsPerPage).thenReturn(Page.MAX_DOCUMENT_PER_PAGE)
    when(appConfig.isSeizedAndDestroyedEnabled).thenReturn(false)
  }

  override protected def afterEach(): Unit = reset(mockCustomsDeclareExportsConnector, dashboard, paginationConfig, appConfig)

  def queryStringCaptor: String = {
    val captor = ArgumentCaptor.forClass(classOf[String])
    verify(mockCustomsDeclareExportsConnector).fetchSubmissionPage(captor.capture())(any(), any())
    captor.getValue
  }

  private def requestWithGroups(groups: String) = FakeRequest("GET", s"/customs-declare-exports/dashboard?groups=$groups&page=1")

  def pageOfSubmissionsCaptor: PageOfSubmissions = {
    val captor = ArgumentCaptor.forClass(classOf[PageOfSubmissions])
    verify(dashboard).apply(captor.capture())(any(), any())
    captor.getValue
  }

  "DashboardController.displayOutcomePage" should {
    "return 200 (OK)" when {
      "display list of submissions method is invoked" in {
        when(mockCustomsDeclareExportsConnector.fetchSubmissionPage(any())(any(), any())).thenReturn(Future.successful(pageOfSubmissions))

        val result = controller.displayPage(getRequest())

        status(result) mustBe OK
        pageOfSubmissionsCaptor mustBe pageOfSubmissions
      }
    }

    "request the status groups of the 4 original tabs" when {
      "the 'seizedAndDestroyed' feature is disabled" in {
        when(mockCustomsDeclareExportsConnector.fetchSubmissionPage(any())(any(), any())).thenReturn(Future.successful(pageOfSubmissions))

        status(controller.displayPage(getRequest())) mustBe OK

        queryStringCaptor must include("groups=submitted,action,rejected,cancelled")
        queryStringCaptor must not include s"$SeizedOrDestroyedStatuses"
      }
    }

    "request the status groups including 'seized'" when {
      "the 'seizedAndDestroyed' feature is enabled" in {
        when(appConfig.isSeizedAndDestroyedEnabled).thenReturn(true)
        when(mockCustomsDeclareExportsConnector.fetchSubmissionPage(any())(any(), any())).thenReturn(Future.successful(pageOfSubmissions))

        status(controller.displayPage(getRequest())) mustBe OK

        queryStringCaptor must include("groups=submitted,action,rejected,cancelled,seized")
      }
    }

    "fetch the 'seized' status group when requested" when {
      "the 'seizedAndDestroyed' feature is enabled" in {
        when(appConfig.isSeizedAndDestroyedEnabled).thenReturn(true)
        val page = pageOfSubmissions.copy(statusGroup = SeizedOrDestroyedStatuses)
        when(mockCustomsDeclareExportsConnector.fetchSubmissionPage(any())(any(), any())).thenReturn(Future.successful(page))

        status(controller.displayPage(requestWithGroups("seized"))) mustBe OK

        queryStringCaptor must startWith("groups=seized&page=1")
        pageOfSubmissionsCaptor mustBe page
      }
    }

    "return 303 (SEE_OTHER) and redirect to the dashboard" when {
      "the 'seized' status group is requested and the 'seizedAndDestroyed' feature is disabled" in {
        val result = controller.displayPage(requestWithGroups("seized"))

        status(result) mustBe SEE_OTHER
        redirectLocation(result) mustBe Some(toDashboard.url)
        verify(mockCustomsDeclareExportsConnector, never()).fetchSubmissionPage(any())(any(), any())
      }
    }
  }
}
