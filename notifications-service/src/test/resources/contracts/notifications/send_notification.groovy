package contracts.notifications

import org.springframework.cloud.contract.spec.Contract

Contract.make {
    name "send_notification"
    request {
        method POST()
        url "/api/notifications"
        headers {
            contentType(applicationJson())
        }
        body(
                login: $(consumer(anyNonBlankString()), producer("ivan")),
                eventType: $(consumer(anyNonBlankString()), producer("DEPOSIT")),
                message: $(consumer(anyNonBlankString()), producer("Deposit completed"))
        )
    }
    response {
        status OK()
    }
}
