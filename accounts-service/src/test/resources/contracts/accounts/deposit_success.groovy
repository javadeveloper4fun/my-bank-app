package contracts.accounts

import org.springframework.cloud.contract.spec.Contract

Contract.make {
    name "deposit_success"
    request {
        method POST()
        url "/api/accounts/internal/deposit"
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
        body(1100.00)
    }
}
