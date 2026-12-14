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

import config.{AppConfig, PaginationConfig}
import connectors.CustomsDeclareExportsConnector
import controllers.actions.{AuthAction, VerifiedEmailAction}
import models.declaration.submissions.StatusGroup.{dashboardStatusGroups, SeizedOrDestroyedStatuses}
import play.api.i18n.I18nSupport
import play.api.mvc._
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendController
import views.dashboard.DashboardHelper.{toDashboard, Groups, Limit}
import views.html.dashboard.dashboard

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class DashboardController @Inject() (
  authenticate: AuthAction,
  verifyEmail: VerifiedEmailAction,
  customsDeclareExportsConnector: CustomsDeclareExportsConnector,
  paginationConfig: PaginationConfig,
  appConfig: AppConfig,
  mcc: MessagesControllerComponents,
  dashboard: dashboard
)(implicit ec: ExecutionContext)
    extends FrontendController(mcc) with I18nSupport {

  val displayPage: Action[AnyContent] = (authenticate andThen verifyEmail).async { implicit request =>
    if (isSeizedOrDestroyedGroupRequestedWhileDisabled) Future.successful(Redirect(toDashboard))
    else
      customsDeclareExportsConnector
        .fetchSubmissionPage(queryString)
        .map(pageOfSubmissions => Ok(dashboard(pageOfSubmissions)))
  }

  def groups: String = dashboardStatusGroups(appConfig.isSeizedAndDestroyedEnabled).mkString(",")

  private def isSeizedOrDestroyedGroupRequestedWhileDisabled(implicit request: Request[_]): Boolean =
    !appConfig.isSeizedAndDestroyedEnabled &&
      request.getQueryString(Groups).exists(_.split(",").contains(SeizedOrDestroyedStatuses.toString))

  private def queryString(implicit request: Request[_]) = {
    val queryString = request.getQueryString(Groups).fold(s"${request.target.queryString}&$Groups=$groups") { _ =>
      request.target.queryString
    }
    if (request.getQueryString(Limit).isEmpty) s"${queryString}&$Limit=${paginationConfig.itemsPerPage}" else queryString
  }
}
