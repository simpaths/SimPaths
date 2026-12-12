---
title: Wealth
---

# Wealth

<div class="module-detail" markdown>

<p class="module-detail__lead">The UK model tracks how saving, changes in housing equity, pension accumulation and inheritance affect wealth over the life course. Two families with the same net wealth can hold very different amounts of housing equity, financial assets and debt.</p>

A benefit unit consists of a single adult or a couple and any dependent children. The model records non-pension wealth for the benefit unit and projects private pension wealth for each adult. The two projections can be enabled separately. The methods below describe the UK development version with these projections enabled.

## Saving and non-pension wealth

The model starts from the previous year's balance. It adds saving out of disposable income, any pension lump sum received and the net return on housing. The [consumption specification](consumption.md#discretionary-consumption) determines how much of the unit's resources it spends.

The model then allocates the balance between housing and financial wealth. For a given level of non-pension wealth, an increase in housing equity leaves less in net financial assets.

## Housing and mortgages

The model first projects whether the benefit unit owns a home, taking account of whether it owned one in the previous year. Separate equations estimate housing equity for new and continuing owners. For owners, the model also projects whether they have a mortgage and, if so, the outstanding balance.

Housing equity is the value of the property less outstanding mortgage debt. The model uses the opening property value and mortgage balance to calculate the housing return net of mortgage interest.

## Financial assets and unsecured debt

Net financial wealth is the balance left after deducting housing equity from non-pension wealth. The model projects unsecured borrowing separately. This allows two units with the same net financial wealth to hold different amounts of savings and debt. Financial balances also enter the calculation of [capital income](investment-income.md#capital-income).

## Private pensions

The model tracks each adult's private pension wealth and combines the balances within the benefit unit. [Private pension income](investment-income.md#private-pension-income) describes how pension resources translate into income in retirement.

## Inheritance and bequests

When one partner dies, the surviving partner retains the unit's pooled non-pension wealth. When the last responsible adult dies, the model distributes any positive net estate. Transfers between living people are [under development](../roadmap.md#macroeconomic-context-and-transfers-between-households).

## Implementation

The [annual schedule](https://github.com/simpaths/SimPaths/blob/develop/src/main/java/simpaths/model/SimPathsModel.java) sets the order of updates. The UK code separates [non-pension wealth](https://github.com/simpaths/SimPaths/blob/develop/src/main/java/simpaths/model/benefitunit/WealthNonPension.java), [housing](https://github.com/simpaths/SimPaths/blob/develop/src/main/java/simpaths/model/benefitunit/WealthHousing.java), [financial assets and debt](https://github.com/simpaths/SimPaths/blob/develop/src/main/java/simpaths/model/benefitunit/WealthFinancial.java), [private pensions](https://github.com/simpaths/SimPaths/blob/develop/src/main/java/simpaths/model/person/PrivatePension.java) and [inheritance](https://github.com/simpaths/SimPaths/blob/develop/src/main/java/simpaths/model/InheritanceModule.java).

</div>
