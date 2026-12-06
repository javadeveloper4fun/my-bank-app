package contracts.accounts

import org.springframework.cloud.contract.spec.Contract

Contract.make {
    name "withdraw_success"
    request {
        method POST()
        url "/api/accounts/internal/withdraw"
        headers {
            contentType(applicationJson())
        }
        body(
                login: "ivan",
                amount: 100
        )
    }
    response {
        status OK()
        headers {
            contentType(applicationJson())
        }
        body(900.00)
    }
}
