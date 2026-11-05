package com.ledgerai.personal

object RewardPosting {
    suspend fun receive(db:LedgerDatabase,reward:PendingReward,account:String,amount:Long,date:String)=ReviewedMutation.commit(db,"reward-received-${reward.id}","reward_receive","received-${reward.id}",listOf(reward,account,amount,date)) {
        val dao=db.ledger();val latest=dao.currentRewards().firstOrNull {it.id==reward.id}?:error("Reward no longer exists")
        require(latest.status=="Pending" && latest==reward){"Reward changed or already received"}
        require(dao.currentEntries().any {it.id==latest.entryId&&!it.deleted}){"Purchase no longer exists"}
        require(dao.currentAccounts().any {it.id==account&&it.type!="Credit"}){"Choose the bank or wallet that received the cashback"}
        require(java.time.LocalDate.parse(date)<=java.time.LocalDate.now()){"Cashback is pending until it has arrived"}
        val income=Entry(id="received-${reward.id}",type="Income",amount=amount,account=account,date=date,merchant="${reward.merchant} cashback",category=Taxonomy.canonical("Interest & Rewards"),method="reward_received",note="Reward for ${reward.entryId}")
        Finance.validate(income,dao.currentAccounts());require(dao.entry(income.id)==null){"Cashback already recorded"}
        dao.put(income);dao.put(latest.copy(status="Received",amount=amount,receivedEntry=income.id))
    }
}
fun LedgerViewModel.receiveReward(reward:PendingReward,account:String,amount:Long,date:String,done:()->Unit)=run {
    RewardPosting.receive(db,reward,account,amount,date);message.value="Cashback received";done()
}
