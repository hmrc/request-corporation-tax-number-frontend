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

package connectors

import base.SpecBase
import com.github.tomakehurst.wiremock.client.WireMock.*
import com.github.tomakehurst.wiremock.http.Fault
import models.{Submission, SubmissionResponse}
import org.scalatest.concurrent.ScalaFutures
import play.api.Application
import play.api.inject.guice.GuiceApplicationBuilder
import play.api.libs.json.Json
import uk.gov.hmrc.http.HeaderCarrier
import utils.{MockUserAnswers, WireMockHelper}

import scala.concurrent.duration.DurationInt
import scala.concurrent.Await

class CtutrConnectorSpec extends SpecBase with WireMockHelper with ScalaFutures {

  lazy val connectorApp: Application =
    new GuiceApplicationBuilder()
      .configure("microservice.services.request-corporation-tax-number.port" -> server.port())
      .build()

  lazy val connector: CtutrConnector = connectorApp.injector.instanceOf[CtutrConnector]

  val submissionPath: String = "/request-corporation-tax-number/submission"

  "submission" must {

    given hc: HeaderCarrier = HeaderCarrier()
    val answers             = MockUserAnswers.minimalValidUserAnswers()
    val submission          = Submission(answers)

    val expectedRequestBody: String =
      """ |{
        |  "companyDetails": {
        |    "companyReferenceNumber": "1234567",
        |    "companyName": "company name"
        |  }
        |}""".stripMargin

    "return an Submission Response when the HTTP call succeeds" in {
      server.stubFor(
        post(urlEqualTo(submissionPath))
          .withRequestBody(equalToJson(expectedRequestBody))
          .willReturn(
            aResponse()
              .withStatus(200)
              .withHeader("Content-Type", "application/json")
              .withBody(
                """ |{
                  |  "id": "id",
                  |  "filename": "filename"
                  |}""".stripMargin
              )
          )
      )

      val futureResult = connector.ctutrSubmission(Json.toJson(submission))
      Await.result(futureResult, 5.seconds) mustBe Some(SubmissionResponse("id", "filename"))
    }

    "return nothing when the HTTP call fails" in {
      val enrolment = Submission(answers)
      server.stubFor(
        post(urlEqualTo(submissionPath))
          .willReturn(aResponse().withStatus(500))
      )

      val futureResult = connector.ctutrSubmission(Json.toJson(enrolment))
      Await.result(futureResult, 5.seconds) mustBe None
    }

    "return None when the connection is reset" in {
      server.stubFor(
        post(urlEqualTo(submissionPath))
          .willReturn(aResponse().withFault(Fault.CONNECTION_RESET_BY_PEER))
      )

      val futureResult = connector.ctutrSubmission(Json.toJson(submission))
      Await.result(futureResult, 5.seconds) mustBe None
    }

  }

}
