<%@ include file="header.jspf" %>
<div class="heading"><div><p class="eyebrow">OVERVIEW</p><h1>Clinic dashboard</h1><p class="muted">Monitor appointments and patient flow at a glance.</p></div><a class="button" href="<%=base%>/app?page=booking">+ Book appointment</a></div>
<%@ include file="filters.jspf" %><%@ include file="counts.jspf" %>
<%@ include file="queue-table.jspf" %><%@ include file="footer.jspf" %>
