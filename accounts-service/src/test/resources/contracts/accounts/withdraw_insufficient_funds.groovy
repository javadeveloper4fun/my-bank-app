package contracts.accounts

import org.springframework.cloud.contract.spec.Contract

Contract.make {
    name "withdraw_insufficient_funds"
    request {
        method POST()
        url "/api/accounts/internal/withdraw"
        headers {
            contentType(applicationJson())
        }
        body(
                login: "ivan",
                amount: 999999
        )
    }
    response {
        status BAD_REQUEST()
        headers {
            contentType(applicationJson())
        }
        body(
                message: "Недостаточно средств на счёте"
        )
    }
}
