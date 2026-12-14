/*
 * Copyright 2026 HM Revenue & Customs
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

package models.declaration.submissions

import base.UnitSpec
import models.declaration.submissions.EnhancedStatus._
import models.declaration.submissions.StatusGroup.{
  dashboardStatusGroups,
  statusGroups,
  ActionRequiredStatuses,
  CancelledStatuses,
  RejectedStatuses,
  SeizedOrDestroyedStatuses,
  StatusGroup,
  SubmittedStatuses
}
import play.api.libs.json.{JsString, Json}

class EnhancedStatusSpec extends UnitSpec {

  "EnhancedStatus" should {

    "read the seized and destroyed statuses returned by the backend" in {
      JsString("GOODS_SEIZED").as[EnhancedStatus] mustBe GOODS_SEIZED
      JsString("GOODS_DESTROYED").as[EnhancedStatus] mustBe GOODS_DESTROYED
    }

    "write the seized and destroyed statuses with the same names used by the backend" in {
      Json.toJson(GOODS_SEIZED) mustBe JsString("GOODS_SEIZED")
      Json.toJson(GOODS_DESTROYED) mustBe JsString("GOODS_DESTROYED")
    }
  }

  "EnhancedStatus.seizedOrDestroyedStatuses" should {
    "contain only GOODS_SEIZED and GOODS_DESTROYED" in {
      seizedOrDestroyedStatuses mustBe Set(GOODS_SEIZED, GOODS_DESTROYED)
    }

    "not be included in the action-needed, cancelled or rejected statuses" in {
      actionRequiredStatuses.intersect(seizedOrDestroyedStatuses) mustBe empty
      cancelledStatuses.intersect(seizedOrDestroyedStatuses) mustBe empty
      rejectedStatuses.intersect(seizedOrDestroyedStatuses) mustBe empty
    }
  }

  "EnhancedStatus.toStatusGroup" should {
    "return SeizedOrDestroyedStatuses for GOODS_SEIZED and GOODS_DESTROYED" in {
      toStatusGroup(GOODS_SEIZED) mustBe SeizedOrDestroyedStatuses
      toStatusGroup(GOODS_DESTROYED) mustBe SeizedOrDestroyedStatuses
    }

    "still return SubmittedStatuses for DETAINED" in {
      toStatusGroup(DETAINED) mustBe SubmittedStatuses
    }
  }

  "StatusGroup" should {
    "read the 'seized' group returned by the backend" in {
      JsString("seized").as[StatusGroup] mustBe SeizedOrDestroyedStatuses
    }

    "not include the 'seized' group in the default dashboard tabs" in {
      statusGroups must not contain SeizedOrDestroyedStatuses
    }

    "list the dashboard tabs without the 'seized' group when the 'seizedAndDestroyed' feature is disabled" in {
      dashboardStatusGroups(seizedAndDestroyedEnabled = false) mustBe
        List(SubmittedStatuses, ActionRequiredStatuses, RejectedStatuses, CancelledStatuses)
    }

    "list the dashboard tabs with the 'seized' group last when the 'seizedAndDestroyed' feature is enabled" in {
      dashboardStatusGroups(seizedAndDestroyedEnabled = true) mustBe
        List(SubmittedStatuses, ActionRequiredStatuses, RejectedStatuses, CancelledStatuses, SeizedOrDestroyedStatuses)
    }
  }

  "SubmissionStatus" should {
    "read the seized and destroyed statuses" in {
      JsString("GOODS_SEIZED").as[SubmissionStatus.SubmissionStatus] mustBe SubmissionStatus.GOODS_SEIZED
      JsString("GOODS_DESTROYED").as[SubmissionStatus.SubmissionStatus] mustBe SubmissionStatus.GOODS_DESTROYED
    }
  }
}
